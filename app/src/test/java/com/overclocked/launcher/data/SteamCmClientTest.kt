package com.overclocked.launcher.data

import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Pure-JVM tests for the Steam CM wire protocol ([SteamCmProtocol])
 * and the chat helpers in [SteamChat]. No Android APIs, no network —
 * the CM session itself can only be proven by Chris's on-device test.
 */
class SteamCmClientTest {

    @Test
    fun protoWriterReaderRoundTrip() {
        val bytes = SteamCmProtocol.ProtoWriter()
            .varintField(1, 65581L)
            .stringField(108, "refresh-token-value")
            .varintField(33, 2L)
            .fixed64Field(30, 76561198000000001L)
            .fixed32Field(5, 1_700_000_000)
            .bytesField(40, byteArrayOf(1, 2, 3))
            .toByteArray()
        val f = SteamCmProtocol.ProtoReader(bytes).fields()
        assertEquals(65581L, f.varint(1))
        assertEquals("refresh-token-value", f.string(108))
        assertEquals(2L, f.varint(33))
        assertEquals(76561198000000001L, f.fixed64(30))
        assertEquals(1_700_000_000, f.fixed32(5))
        assertTrue(f.bytes(40)!!.contentEquals(byteArrayOf(1, 2, 3)))
        assertNull(f.varint(999))
    }

    @Test
    fun logonBodyHasRefreshTokenInAccessTokenField() {
        val body = SteamCmClient.buildLogonBody("my-refresh-token", "testuser")
        val f = SteamCmProtocol.ProtoReader(body).fields()
        // The trap: CM logon takes the REFRESH token in access_token.
        assertEquals("my-refresh-token", f.string(108))
        assertEquals(2L, f.varint(33)) // chat_mode = new chat
        assertEquals(-500L, f.varint(7)) // client_os_type = AndroidUnknown
        assertEquals(528L, f.varint(111)) // gaming_device_type, as QR login
        assertEquals(65581L, f.varint(1)) // protocol_version
        assertEquals("testuser", f.string(50))
        assertEquals("Rift on Odin", f.string(96)) // Build.MODEL is null on JVM
        // Obfuscated private IP is a nested CMsgIPAddress (field 11).
        val ipBytes = f.bytes(11)
        assertNotNull(ipBytes)
        val ipFields = SteamCmProtocol.ProtoReader(ipBytes!!).fields()
        assertNotNull(ipFields.fixed32(1))
    }

    @Test
    fun cmMessageBuildParseRoundTrip() {
        val body = SteamCmProtocol.ProtoWriter()
            .fixed64Field(1, 76561198000000002L)
            .stringField(3, "hello")
            .toByteArray()
        val header = SteamCmProtocol.CmHeader(
            steamId = 76561198000000001L,
            sessionId = 42,
            jobSource = 7L,
            targetJobName = "FriendMessages.SendMessage#1",
        )
        val framed = SteamCmProtocol.buildCmMessage(
            SteamCmProtocol.EMSG_SERVICE_METHOD_CALL_FROM_CLIENT,
            header,
            body,
        )
        val parsed = SteamCmProtocol.parseCmMessage(framed)
        assertNotNull(parsed)
        parsed!!
        assertEquals(
            SteamCmProtocol.EMSG_SERVICE_METHOD_CALL_FROM_CLIENT,
            parsed.emsg,
        )
        assertEquals(76561198000000001L, parsed.header.steamId)
        assertEquals(42, parsed.header.sessionId)
        assertEquals(7L, parsed.header.jobSource)
        assertEquals("FriendMessages.SendMessage#1", parsed.header.targetJobName)
        assertTrue(parsed.body.contentEquals(body))
    }

    @Test
    fun cmMessageParseRejectsShortBytes() {
        assertNull(SteamCmProtocol.parseCmMessage(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun serviceMethodResponseCompletesPendingJob() {
        // Regression: real service responses arrive as EMsg 147
        // (ServiceMethodResponse) with target_job_name WITHOUT a
        // "_Response" suffix — node-steam-user appends that suffix
        // locally, the CM never sends it. Dispatch used to require
        // EMsg 146 + "_Response", so every GetRecentMessages /
        // SendMessage response was silently dropped and the call
        // timed out after 10s ("took too long").
        val jobId = 4242L
        val pending =
            ConcurrentHashMap<Long, CompletableDeferred<SteamCmProtocol.CmMessage>>()
        val deferred = CompletableDeferred<SteamCmProtocol.CmMessage>()
        pending[jobId] = deferred
        val frame = SteamCmProtocol.buildCmMessage(
            SteamCmProtocol.EMSG_SERVICE_METHOD_RESPONSE,
            SteamCmProtocol.CmHeader(
                jobTarget = jobId,
                targetJobName = "FriendMessages.SendMessage#1",
            ),
            byteArrayOf(1, 2, 3),
        )
        val msg = SteamCmProtocol.parseCmMessage(frame)
        assertNotNull(msg)
        msg!!
        val route = SteamCmProtocol.routeInbound(msg)
        assertEquals(SteamCmProtocol.InboundRoute.ServiceResponse(jobId), route)
        // The same completion handleCmBytes performs for this route.
        val job = (route as SteamCmProtocol.InboundRoute.ServiceResponse).job
        assertTrue(pending.remove(job)?.complete(msg) == true)
        assertTrue(deferred.isCompleted)
        assertTrue(pending.isEmpty())
    }

    @Test
    fun serviceMethodNotificationRoutesToIncomingOnly() {
        // 146 is server→client notifications: IncomingMessage still
        // routes to the incoming flow…
        val notification = SteamCmProtocol.buildCmMessage(
            SteamCmProtocol.EMSG_SERVICE_METHOD,
            SteamCmProtocol.CmHeader(
                targetJobName = "FriendMessagesClient.IncomingMessage#1",
            ),
            byteArrayOf(),
        )
        assertEquals(
            SteamCmProtocol.InboundRoute.IncomingMessage,
            SteamCmProtocol.routeInbound(
                SteamCmProtocol.parseCmMessage(notification)!!,
            ),
        )
        // …but a "_Response" name on 146 no longer completes a
        // pending job — responses are 147, full stop.
        val legacyShape = SteamCmProtocol.buildCmMessage(
            SteamCmProtocol.EMSG_SERVICE_METHOD,
            SteamCmProtocol.CmHeader(
                jobTarget = 7L,
                targetJobName = "FriendMessages.SendMessage#1_Response",
            ),
            byteArrayOf(),
        )
        assertEquals(
            SteamCmProtocol.InboundRoute.Ignore,
            SteamCmProtocol.routeInbound(
                SteamCmProtocol.parseCmMessage(legacyShape)!!,
            ),
        )
    }

    @Test
    fun wsBinaryFrameRoundTrip() {
        val payload = "cm-payload-bytes".toByteArray(Charsets.UTF_8)
        val frame = SteamCmProtocol.encodeWsBinaryFrame(payload)
        // Server frames are unmasked; the reader must accept masked too.
        val reader = SteamCmProtocol.WsFrameReader(ByteArrayInputStream(frame))
        val decoded = reader.readFrame()
        assertTrue(decoded is SteamCmProtocol.WsFrame.Binary)
        assertTrue((decoded as SteamCmProtocol.WsFrame.Binary).payload.contentEquals(payload))
    }

    @Test
    fun wsReaderHandlesUnmaskedServerFrameAndPing() {
        // Hand-built unmasked server binary frame: FIN + opcode 2, len 5.
        val serverFrame = byteArrayOf(0x82.toByte(), 0x05) + "hello".toByteArray(Charsets.UTF_8)
        // Followed by an unmasked ping (FIN + opcode 9, len 0).
        val pingFrame = byteArrayOf(0x89.toByte(), 0x00)
        val all = serverFrame + pingFrame
        val reader = SteamCmProtocol.WsFrameReader(ByteArrayInputStream(all))
        val first = reader.readFrame()
        assertTrue(first is SteamCmProtocol.WsFrame.Binary)
        assertTrue((first as SteamCmProtocol.WsFrame.Binary).payload.contentEquals("hello".toByteArray()))
        val second = reader.readFrame()
        assertTrue(second is SteamCmProtocol.WsFrame.Ping)
    }

    @Test
    fun wsReaderReassemblesFragments() {
        // Two fragments: "hel" (FIN=0, opcode 2) + "lo" (FIN=1, opcode 0).
        val frag1 = byteArrayOf(0x02.toByte(), 0x03) + "hel".toByteArray(Charsets.UTF_8)
        val frag2 = byteArrayOf(0x80.toByte(), 0x02) + "lo".toByteArray(Charsets.UTF_8)
        val reader = SteamCmProtocol.WsFrameReader(ByteArrayInputStream(frag1 + frag2))
        val frame = reader.readFrame()
        assertTrue(frame is SteamCmProtocol.WsFrame.Binary)
        assertTrue((frame as SteamCmProtocol.WsFrame.Binary).payload.contentEquals("hello".toByteArray()))
    }

    @Test
    fun multiUnpackSplitsSubMessages() {
        val sub1 = SteamCmProtocol.buildCmMessage(
            SteamCmProtocol.EMSG_CLIENT_HEARTBEAT,
            SteamCmProtocol.CmHeader(),
            byteArrayOf(),
        )
        val sub2 = SteamCmProtocol.buildCmMessage(
            SteamCmProtocol.EMSG_CLIENT_LOGOFF,
            SteamCmProtocol.CmHeader(),
            byteArrayOf(9, 9),
        )
        val packed = ByteArrayOutputStream()
        for (sub in listOf(sub1, sub2)) {
            SteamCmProtocol.writeInt32LE(packed, sub.size)
            packed.write(sub)
        }
        val body = SteamCmProtocol.ProtoWriter()
            .varintField(1, 0L) // size_unzipped = 0 (not gzipped)
            .bytesField(2, packed.toByteArray())
            .toByteArray()
        val out = SteamCmProtocol.unpackMulti(body)
        assertEquals(2, out.size)
        assertTrue(out[0].contentEquals(sub1))
        assertTrue(out[1].contentEquals(sub2))
    }

    @Test
    fun chatMessageIdDedupsSameSecond() {
        assertEquals("1700000000:3", steamChatMessageId(1_700_000_000, 3))
        assertTrue(steamChatMessageId(1_700_000_000, 3) != steamChatMessageId(1_700_000_000, 4))
        assertTrue(steamChatMessageId(1_700_000_000, 3) != steamChatMessageId(1_700_000_001, 3))
    }

    @Test
    fun tokenAudiencesDistinguishMobileAppFromSteamClient() {
        // The Dec 10, 2026 code-5 root cause: CM logon needs the
        // `client` audience, which only SteamClient-platform tokens
        // carry. MobileApp tokens must be detected so loadTokens can
        // route them to a fresh QR sign-in.
        val mobile = SteamAuth.audiencesFromPayloadJson(
            "{\"iss\":\"steam\",\"aud\":[\"web\",\"mobile\"],\"sub\":\"76561198000000001\"}",
        )
        assertEquals(setOf("web", "mobile"), mobile)
        assertTrue("client" !in mobile)
        val client = SteamAuth.audiencesFromPayloadJson(
            "{\"iss\":\"steam\",\"aud\":[\"web\",\"client\"],\"sub\":\"76561198000000001\"}",
        )
        assertEquals(setOf("web", "client"), client)
        // Single-string aud and a missing aud both parse safely.
        assertEquals(
            setOf("client"),
            SteamAuth.audiencesFromPayloadJson("{\"aud\":\"client\"}"),
        )
        assertTrue(SteamAuth.audiencesFromPayloadJson("{\"sub\":\"1\"}").isEmpty())
    }

    @Test
    fun stripSteamMarkupRemovesBbcode() {
        assertEquals("hi there", stripSteamMarkup("[b]hi[/b] there"))
        assertEquals("link", stripSteamMarkup("[url=https://example.com]link[/url]"))
        assertEquals("plain :smile: text", stripSteamMarkup("plain :smile: text"))
        assertEquals("", stripSteamMarkup("[i][/i]"))
    }
}
