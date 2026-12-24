// discord_jni.cpp — JNI glue for the Discord Social SDK.
//
// Implements the existing DiscordNative surface (auth, friends, DMs,
// Rich Presence) plus 0.6.0 voice, lobby, and activity-invite calls.
// nativeInit matches the shipped B73 glue: log callback, status
// callback, then Ready before the session is reported linked.
// CMake always builds libdiscord_social.so from this file against the
// Discord Social SDK prefab in discord_partner_sdk.aar. The library
// must export full SDK login plus the 0.6 calling and invite JNI.
//
// Kotlin never calls these entry points unless the .so loaded.

#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"

#include <android/log.h>
#include <jni.h>
#include <atomic>
#include <chrono>
#include <condition_variable>
#include <cstdio>
#include <ctime>
#include <memory>
#include <mutex>
#include <optional>
#include <string>
#include <thread>
#include <unordered_map>
#include <vector>

#define JNI_FN(name) \
    Java_com_overclocked_launcher_data_DiscordSocial_00024DiscordNative_##name

namespace {

std::shared_ptr<discordpp::Client> g_client;
std::mutex g_clientMutex;
std::atomic<bool> g_pumpRunning{false};
std::thread g_pumpThread;

std::string g_authState = "idle";
std::string g_authError;
std::string g_accessToken;
std::string g_refreshToken;
std::string g_tokenType;
std::string g_scopes;
int32_t g_expiresIn = 0;
std::mutex g_authMutex;
std::atomic<bool> g_clientReady{false};
std::atomic<bool> g_awaitingReady{false};

std::mutex g_msgMutex;
std::vector<std::string> g_incoming;

std::mutex g_eventMutex;
std::vector<std::string> g_inviteEvents;
std::vector<std::string> g_joinSecrets;
std::unordered_map<uint64_t, discordpp::ActivityInvite> g_storedInvites;
std::string g_callStatus = "Disconnected";
std::string g_callError;
bool g_callMuted = false;
bool g_callDeafened = false;
uint64_t g_callLobbyId = 0;
uint64_t g_callConnectedAtMs = 0;
std::unordered_map<uint64_t, bool> g_speaking;
std::optional<discordpp::Call> g_call;

std::mutex g_lobbyMutex;
std::condition_variable g_lobbyCv;
bool g_lobbyDone = false;
bool g_lobbyOk = false;
uint64_t g_lobbyId = 0;
std::string g_lobbyError;

std::mutex g_inviteMutex;
std::condition_variable g_inviteCv;
bool g_inviteDone = false;
bool g_inviteOk = false;
std::string g_inviteError;
std::string g_acceptedSecret;

uint64_t g_appId = 0;

std::string jstringToStd(JNIEnv* env, jstring s) {
    if (s == nullptr) return {};
    const char* chars = env->GetStringUTFChars(s, nullptr);
    std::string out(chars != nullptr ? chars : "");
    if (chars != nullptr) env->ReleaseStringUTFChars(s, chars);
    return out;
}

std::string jsonEscape(const std::string& in) {
    std::string out;
    out.reserve(in.size() + 2);
    for (char c : in) {
        switch (c) {
            case '"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\n': out += "\\n"; break;
            case '\r': out += "\\r"; break;
            case '\t': out += "\\t"; break;
            default:
                if (static_cast<unsigned char>(c) < 0x20) {
                    char buf[8];
                    snprintf(buf, sizeof(buf), "\\u%04x", c);
                    out += buf;
                } else {
                    out += c;
                }
        }
    }
    return out;
}

jobjectArray toJavaArray(JNIEnv* env, const std::vector<std::string>& lines) {
    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray out = env->NewObjectArray(
        static_cast<jsize>(lines.size()), stringClass, nullptr);
    for (jsize i = 0; i < static_cast<jsize>(lines.size()); ++i) {
        env->SetObjectArrayElement(out, i, env->NewStringUTF(lines[i].c_str()));
    }
    return out;
}

void setAuth(const std::string& state, const std::string& error = {}) {
    std::lock_guard<std::mutex> lock(g_authMutex);
    g_authState = state;
    g_authError = error;
}

void startPump() {
    if (g_pumpRunning.exchange(true)) return;
    g_pumpThread = std::thread([] {
        while (g_pumpRunning.load()) {
            discordpp::RunCallbacks();
            std::this_thread::sleep_for(std::chrono::milliseconds(16));
        }
    });
}

void stopPump() {
    if (!g_pumpRunning.exchange(false)) return;
    if (g_pumpThread.joinable()) g_pumpThread.join();
}

std::string inviteToJson(const discordpp::ActivityInvite& invite, bool updated) {
    return std::string("{\"senderId\":\"") + std::to_string(invite.SenderId()) +
        "\",\"channelId\":\"" + std::to_string(invite.ChannelId()) +
        "\",\"messageId\":\"" + std::to_string(invite.MessageId()) +
        "\",\"type\":" + std::to_string(static_cast<int>(invite.Type())) +
        ",\"applicationId\":\"" + std::to_string(invite.ApplicationId()) +
        "\",\"parentApplicationId\":\"" + std::to_string(invite.ParentApplicationId()) +
        "\",\"partyId\":\"" + jsonEscape(invite.PartyId()) +
        "\",\"sessionId\":\"" + jsonEscape(invite.SessionId()) +
        "\",\"valid\":" + (invite.IsValid() ? "true" : "false") +
        ",\"updated\":" + (updated ? "true" : "false") + "}";
}

void storeInvite(const discordpp::ActivityInvite& invite, bool updated) {
    {
        std::lock_guard<std::mutex> lock(g_eventMutex);
        g_storedInvites[invite.MessageId()] = invite;
        g_inviteEvents.push_back(inviteToJson(invite, updated));
    }
}

std::string messageToJson(const discordpp::MessageHandle& msg) {
    const bool disclosure = msg.DisclosureType().has_value();
    return std::string("{\"id\":\"") + std::to_string(msg.Id()) +
        "\",\"authorId\":\"" + std::to_string(msg.AuthorId()) +
        "\",\"recipientId\":\"" + std::to_string(msg.RecipientId()) +
        "\",\"content\":\"" + jsonEscape(msg.Content()) +
        "\",\"timestamp\":" + std::to_string(msg.SentTimestamp()) +
        ",\"sentFromGame\":" + (msg.SentFromGame() ? "true" : "false") +
        ",\"disclosure\":" + (disclosure ? "true" : "false") + "}";
}

void bindClientCallbacks(discordpp::Client& client) {
    // The shipped B73 glue registered log + status callbacks during
    // nativeInit. Status::Ready is what makes GetCurrentUser and
    // relationships safe; report "linked" only after that.
    client.AddLogCallback([](std::string message, discordpp::LoggingSeverity severity) {
        int prio = ANDROID_LOG_INFO;
        if (severity == discordpp::LoggingSeverity::Error) prio = ANDROID_LOG_ERROR;
        else if (severity == discordpp::LoggingSeverity::Warning) prio = ANDROID_LOG_WARN;
        __android_log_print(prio, "DiscordSocial", "%s", message.c_str());
    }, discordpp::LoggingSeverity::Warning);
    client.SetStatusChangedCallback([](discordpp::Client::Status status,
                                       discordpp::Client::Error error,
                                       int32_t errorDetail) {
        if (status == discordpp::Client::Status::Ready) {
            g_clientReady = true;
            if (g_awaitingReady.exchange(false)) setAuth("linked");
            return;
        }
        if (g_awaitingReady.load() && error != discordpp::Client::Error::None) {
            g_awaitingReady = false;
            g_clientReady = false;
            std::string message = discordpp::Client::ErrorToString(error);
            if (errorDetail != 0) {
                message += " (" + std::to_string(errorDetail) + ")";
            }
            setAuth("error", message.empty() ? "Discord connection failed." : message);
        }
        if (status == discordpp::Client::Status::Disconnected) {
            g_clientReady = false;
        }
    });
    client.SetMessageCreatedCallback([](uint64_t messageId) {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        if (!g_client) return;
        auto handle = g_client->GetMessageHandle(messageId);
        if (!handle.has_value()) return;
        std::lock_guard<std::mutex> q(g_msgMutex);
        g_incoming.push_back(messageToJson(*handle));
    });
    client.SetActivityInviteCreatedCallback([](discordpp::ActivityInvite invite) {
        storeInvite(invite, false);
    });
    client.SetActivityInviteUpdatedCallback([](discordpp::ActivityInvite invite) {
        storeInvite(invite, true);
    });
    client.SetActivityJoinCallback([](std::string joinSecret) {
        std::lock_guard<std::mutex> q(g_eventMutex);
        g_joinSecrets.push_back(std::move(joinSecret));
    });
    client.RegisterLaunchCommand(g_appId, "");
}

void finishToken(discordpp::ClientResult result,
                 std::string accessToken,
                 std::string refreshToken,
                 discordpp::AuthorizationTokenType tokenType,
                 int32_t expiresIn,
                 std::string scopes,
                 bool restoring) {
    if (!result.Successful()) {
        setAuth("error", result.Error().empty() ? "Discord sign-in failed." : result.Error());
        return;
    }
    {
        std::lock_guard<std::mutex> lock(g_authMutex);
        g_accessToken = accessToken;
        g_refreshToken = refreshToken;
        g_expiresIn = expiresIn;
        g_scopes = scopes;
        g_tokenType = tokenType == discordpp::AuthorizationTokenType::Bearer ? "Bearer" : "User";
    }
    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) {
        setAuth("error", "Discord client went away.");
        return;
    }
    client->UpdateToken(tokenType, accessToken, [client, restoring](discordpp::ClientResult update) {
        if (!update.Successful()) {
            setAuth("error", update.Error().empty() ? "Discord token update failed." : update.Error());
            return;
        }
        // Stay in exchanging/restoring until Status::Ready. Reporting
        // linked immediately made GetCurrentUser race the gateway.
        g_clientReady = false;
        g_awaitingReady = true;
        setAuth(restoring ? "restoring" : "exchanging");
        client->Connect();
        if (client->GetStatus() == discordpp::Client::Status::Ready) {
            g_clientReady = true;
            if (g_awaitingReady.exchange(false)) setAuth("linked");
        }
    });
}

discordpp::ActivityGamePlatforms invitePlatforms() {
    const int bits = static_cast<int>(discordpp::ActivityGamePlatforms::Desktop) |
        static_cast<int>(discordpp::ActivityGamePlatforms::IOS) |
        static_cast<int>(discordpp::ActivityGamePlatforms::Android);
    return static_cast<discordpp::ActivityGamePlatforms>(bits);
}

} // namespace

jint JNI_OnLoad(JavaVM* /*vm*/, void* /*reserved*/) {
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jboolean JNICALL
JNI_FN(nativeInit)(JNIEnv* env, jobject /*thiz*/, jstring clientId) {
    const std::string idStr = jstringToStd(env, clientId);
    if (idStr.empty()) return JNI_FALSE;
    uint64_t appId = 0;
    try {
        appId = std::stoull(idStr);
    } catch (...) {
        return JNI_FALSE;
    }

    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (g_client) return JNI_TRUE;

    auto client = std::make_shared<discordpp::Client>();
    client->SetApplicationId(appId);
    g_appId = appId;
    bindClientCallbacks(*client);
    g_client = std::move(client);
    startPump();
    g_clientReady = false;
    g_awaitingReady = false;
    setAuth("idle");
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
JNI_FN(nativeBeginAuthorize)(JNIEnv* /*env*/, jobject /*thiz*/) {
    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) return JNI_FALSE;
    {
        std::lock_guard<std::mutex> lock(g_authMutex);
        // The shipped glue treated a second authorize while one was
        // already in flight as success, so Kotlin kept polling the
        // SDK flow instead of falling through to another sign-in.
        if (g_authState == "waiting" || g_authState == "exchanging") return JNI_TRUE;
    }
    setAuth("waiting");
    auto verifier = client->CreateAuthorizationCodeVerifier();
    discordpp::AuthorizationArgs args;
    args.SetClientId(g_appId);
    args.SetScopes(discordpp::Client::GetDefaultCommunicationScopes());
    args.SetCodeChallenge(verifier.Challenge());
    const std::string codeVerifier = verifier.Verifier();
    client->Authorize(std::move(args), [client, codeVerifier](
            discordpp::ClientResult result, std::string code, std::string redirectUri) {
        if (!result.Successful()) {
            setAuth("error", result.Error().empty() ? "Discord authorization was cancelled." : result.Error());
            return;
        }
        setAuth("exchanging");
        client->GetToken(g_appId, code, codeVerifier, redirectUri,
            [](discordpp::ClientResult tokenResult,
               std::string accessToken,
               std::string refreshToken,
               discordpp::AuthorizationTokenType tokenType,
               int32_t expiresIn,
               std::string scopes) {
                finishToken(std::move(tokenResult), std::move(accessToken), std::move(refreshToken),
                            tokenType, expiresIn, std::move(scopes), false);
            });
    });
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativePollAuthState)(JNIEnv* env, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_authMutex);
    std::string json = std::string("{\"state\":\"") + jsonEscape(g_authState) + "\"";
    if (!g_authError.empty()) {
        json += ",\"error\":\"" + jsonEscape(g_authError) + "\"";
    }
    if (g_authState == "linked") {
        json += ",\"accessToken\":\"" + jsonEscape(g_accessToken) + "\"";
        json += ",\"refreshToken\":\"" + jsonEscape(g_refreshToken) + "\"";
        json += ",\"expiresIn\":" + std::to_string(g_expiresIn);
        json += ",\"tokenType\":\"" + jsonEscape(g_tokenType) + "\"";
        json += ",\"scopes\":\"" + jsonEscape(g_scopes) + "\"";
    }
    json += "}";
    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativeGetCurrentUser)(JNIEnv* env, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (!g_client) return env->NewStringUTF("");
    auto user = g_client->GetCurrentUserV2();
    if (!user.has_value()) return env->NewStringUTF("");
    const std::string name = user->DisplayName().empty() ? user->Username() : user->DisplayName();
    std::string json = std::string("{\"id\":\"") + std::to_string(user->Id()) +
        "\",\"username\":\"" + jsonEscape(name) + "\"}";
    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
JNI_FN(nativeRestoreSession)(JNIEnv* env, jobject /*thiz*/, jstring refreshToken) {
    const std::string refresh = jstringToStd(env, refreshToken);
    if (refresh.empty()) return JNI_FALSE;
    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) return JNI_FALSE;
    setAuth("restoring");
    client->RefreshToken(g_appId, refresh,
        [](discordpp::ClientResult result,
           std::string accessToken,
           std::string newRefresh,
           discordpp::AuthorizationTokenType tokenType,
           int32_t expiresIn,
           std::string scopes) {
            finishToken(std::move(result), std::move(accessToken), std::move(newRefresh),
                        tokenType, expiresIn, std::move(scopes), true);
        });
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
JNI_FN(nativeIsReady)(JNIEnv* /*env*/, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (!g_client) return JNI_FALSE;
    return (g_clientReady.load() ||
            g_client->GetStatus() == discordpp::Client::Status::Ready)
        ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jobjectArray JNICALL
JNI_FN(nativeGetRelationships)(JNIEnv* env, jobject /*thiz*/) {
    std::vector<std::string> lines;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        if (g_client) {
            for (const auto& rel : g_client->GetRelationships()) {
                if (rel.DiscordRelationshipType() != discordpp::RelationshipType::Friend) continue;
                auto user = rel.User();
                if (!user.has_value()) continue;
                const std::string name = user->DisplayName().empty() ? user->Username() : user->DisplayName();
                std::string activity;
                std::string details;
                if (auto game = user->GameActivity()) {
                    activity = game->Name();
                    if (auto d = game->Details()) details = *d;
                }
                std::string line = std::string("{\"id\":\"") +
                    std::to_string(user->Id()) +
                    "\",\"username\":\"" + jsonEscape(name) +
                    "\",\"avatar\":\"" + jsonEscape(user->AvatarUrl(
                        discordpp::UserHandle::AvatarType::Png,
                        discordpp::UserHandle::AvatarType::Png)) +
                    "\",\"status\":\"" + jsonEscape(discordpp::EnumToString(user->Status())) +
                    "\",\"activity\":\"" + jsonEscape(activity) +
                    "\",\"activityDetails\":\"" + jsonEscape(details) + "\"}";
                lines.push_back(std::move(line));
            }
        }
    }
    return toJavaArray(env, lines);
}

extern "C" JNIEXPORT void JNICALL
JNI_FN(nativeSetActivity)(JNIEnv* env, jobject /*thiz*/, jstring details, jstring state) {
    const std::string detailsStr = jstringToStd(env, details);
    const std::string stateStr = jstringToStd(env, state);
    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (!g_client) return;
    discordpp::Activity activity;
    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetName("Rift");
    if (!detailsStr.empty()) activity.SetDetails(detailsStr);
    if (!stateStr.empty()) activity.SetState(stateStr);
    discordpp::ActivityTimestamps timestamps;
    timestamps.SetStart(static_cast<uint64_t>(time(nullptr)) * 1000);
    activity.SetTimestamps(timestamps);
    g_client->UpdateRichPresence(std::move(activity), [](const discordpp::ClientResult&) {});
}

extern "C" JNIEXPORT void JNICALL
JNI_FN(nativeClearActivity)(JNIEnv* /*env*/, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (!g_client) return;
    g_client->ClearRichPresence();
}

extern "C" JNIEXPORT jobjectArray JNICALL
JNI_FN(nativeGetMessages)(JNIEnv* env, jobject /*thiz*/, jstring recipientId, jint limit) {
    const std::string idStr = jstringToStd(env, recipientId);
    uint64_t recipient = 0;
    try { recipient = std::stoull(idStr); } catch (...) { return toJavaArray(env, {}); }

    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) return toJavaArray(env, {});

    std::mutex waitMutex;
    std::condition_variable cv;
    bool done = false;
    std::vector<std::string> lines;
    client->GetUserMessagesWithLimit(recipient, limit,
        [&](discordpp::ClientResult result, std::vector<discordpp::MessageHandle> messages) {
            if (result.Successful()) {
                for (const auto& msg : messages) lines.push_back(messageToJson(msg));
            }
            std::lock_guard<std::mutex> w(waitMutex);
            done = true;
            cv.notify_one();
        });
    {
        std::unique_lock<std::mutex> w(waitMutex);
        cv.wait_for(w, std::chrono::seconds(15), [&] { return done; });
    }
    return toJavaArray(env, lines);
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativeSendMessage)(JNIEnv* env, jobject /*thiz*/, jstring recipientId, jstring content) {
    const std::string idStr = jstringToStd(env, recipientId);
    const std::string text = jstringToStd(env, content);
    uint64_t recipient = 0;
    try { recipient = std::stoull(idStr); } catch (...) {
        return env->NewStringUTF("{\"ok\":false,\"error\":\"Bad recipient\"}");
    }
    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) return env->NewStringUTF("{\"ok\":false,\"error\":\"Discord isn't ready yet\"}");

    std::mutex waitMutex;
    std::condition_variable cv;
    bool done = false;
    std::string out = "{\"ok\":false,\"error\":\"Send timed out\"}";
    client->SendUserMessage(recipient, text,
        [&](discordpp::ClientResult result, uint64_t messageId) {
            if (result.Successful()) {
                out = std::string("{\"ok\":true,\"messageId\":\"") + std::to_string(messageId) + "\"}";
            } else {
                out = std::string("{\"ok\":false,\"error\":\"") + jsonEscape(result.Error()) +
                    "\",\"errorCode\":" + std::to_string(result.ErrorCode()) +
                    ",\"responseBody\":\"" + jsonEscape(result.ResponseBody()) + "\"}";
            }
            std::lock_guard<std::mutex> w(waitMutex);
            done = true;
            cv.notify_one();
        });
    {
        std::unique_lock<std::mutex> w(waitMutex);
        cv.wait_for(w, std::chrono::seconds(15), [&] { return done; });
    }
    return env->NewStringUTF(out.c_str());
}

extern "C" JNIEXPORT jobjectArray JNICALL
JNI_FN(nativePollIncomingMessages)(JNIEnv* env, jobject /*thiz*/) {
    std::vector<std::string> lines;
    {
        std::lock_guard<std::mutex> lock(g_msgMutex);
        lines.swap(g_incoming);
    }
    return toJavaArray(env, lines);
}

extern "C" JNIEXPORT void JNICALL
JNI_FN(nativeSetShowingChat)(JNIEnv* /*env*/, jobject /*thiz*/, jboolean showing) {
    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (!g_client) return;
    g_client->SetShowingChat(showing == JNI_TRUE);
}

extern "C" JNIEXPORT void JNICALL
JNI_FN(nativeShutdown)(JNIEnv* /*env*/, jobject /*thiz*/) {
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        if (g_client && g_callLobbyId != 0) {
            g_client->EndCall(g_callLobbyId, [] {});
        }
        g_call.reset();
        g_callLobbyId = 0;
        g_client.reset();
    }
    {
        std::lock_guard<std::mutex> q(g_eventMutex);
        g_storedInvites.clear();
        g_inviteEvents.clear();
        g_joinSecrets.clear();
    }
    stopPump();
    g_clientReady = false;
    g_awaitingReady = false;
    setAuth("idle");
}

// ----- 0.6.0 voice, lobbies, invites -----

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativeCreateOrJoinLobby)(JNIEnv* env, jobject /*thiz*/, jstring secret) {
    const std::string lobbySecret = jstringToStd(env, secret);
    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) return env->NewStringUTF("{\"ok\":false,\"error\":\"Discord isn't ready yet\"}");
    {
        std::lock_guard<std::mutex> lock(g_lobbyMutex);
        g_lobbyDone = false;
        g_lobbyOk = false;
        g_lobbyId = 0;
        g_lobbyError.clear();
    }
    client->CreateOrJoinLobby(lobbySecret, [](discordpp::ClientResult result, uint64_t lobbyId) {
        std::lock_guard<std::mutex> lock(g_lobbyMutex);
        g_lobbyOk = result.Successful();
        g_lobbyId = lobbyId;
        g_lobbyError = result.Successful() ? "" : result.Error();
        g_lobbyDone = true;
        g_lobbyCv.notify_one();
    });
    std::unique_lock<std::mutex> lock(g_lobbyMutex);
    g_lobbyCv.wait_for(lock, std::chrono::seconds(15), [] { return g_lobbyDone; });
    if (!g_lobbyDone) return env->NewStringUTF("{\"ok\":false,\"error\":\"Lobby timed out\"}");
    if (!g_lobbyOk) {
        std::string json = std::string("{\"ok\":false,\"error\":\"") + jsonEscape(g_lobbyError) + "\"}";
        return env->NewStringUTF(json.c_str());
    }
    std::string json = std::string("{\"ok\":true,\"lobbyId\":\"") + std::to_string(g_lobbyId) + "\"}";
    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativeStartCall)(JNIEnv* env, jobject /*thiz*/, jstring lobbyIdStr) {
    const std::string raw = jstringToStd(env, lobbyIdStr);
    uint64_t lobbyId = 0;
    try { lobbyId = std::stoull(raw); } catch (...) {
        return env->NewStringUTF("{\"ok\":false,\"error\":\"Bad lobby\"}");
    }
    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (!g_client) return env->NewStringUTF("{\"ok\":false,\"error\":\"Discord isn't ready yet\"}");
    auto call = g_client->StartCall(lobbyId);
    if (!call) {
        auto existing = g_client->GetCall(lobbyId);
        if (!existing) return env->NewStringUTF("{\"ok\":false,\"error\":\"Could not start the call\"}");
        call = std::move(existing);
    }
    g_call = std::move(call);
    g_callLobbyId = lobbyId;
    g_callMuted = false;
    g_callDeafened = false;
    {
        std::lock_guard<std::mutex> q(g_eventMutex);
        g_speaking.clear();
        g_callConnectedAtMs = 0;
    }
    g_call->SetStatusChangedCallback([](discordpp::Call::Status status, discordpp::Call::Error error, int32_t) {
        std::lock_guard<std::mutex> q(g_eventMutex);
        g_callStatus = discordpp::EnumToString(status);
        if (error != discordpp::Call::Error::None) {
            g_callError = "Voice error";
        } else {
            g_callError.clear();
        }
        if (status == discordpp::Call::Status::Connected && g_callConnectedAtMs == 0) {
            g_callConnectedAtMs = static_cast<uint64_t>(time(nullptr)) * 1000;
        }
        if (status == discordpp::Call::Status::Disconnected) {
            g_callConnectedAtMs = 0;
            g_speaking.clear();
        }
    });
    g_call->SetSpeakingStatusChangedCallback([](uint64_t userId, bool isPlayingSound) {
        std::lock_guard<std::mutex> q(g_eventMutex);
        g_speaking[userId] = isPlayingSound;
    });
    g_callStatus = discordpp::EnumToString(g_call->GetStatus());
    if (g_callStatus == "Connected") {
        std::lock_guard<std::mutex> q(g_eventMutex);
        if (g_callConnectedAtMs == 0) {
            g_callConnectedAtMs = static_cast<uint64_t>(time(nullptr)) * 1000;
        }
    }
    std::string json = std::string("{\"ok\":true,\"status\":\"") + jsonEscape(g_callStatus) + "\"}";
    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativeEndCall)(JNIEnv* env, jobject /*thiz*/) {
    std::shared_ptr<discordpp::Client> client;
    uint64_t lobbyId = 0;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
        lobbyId = g_callLobbyId;
        g_call.reset();
        g_callLobbyId = 0;
        g_callMuted = false;
        g_callDeafened = false;
    }
    {
        std::lock_guard<std::mutex> q(g_eventMutex);
        g_speaking.clear();
        g_callConnectedAtMs = 0;
    }
    if (!client || lobbyId == 0) {
        std::lock_guard<std::mutex> q(g_eventMutex);
        g_callStatus = "Disconnected";
        return env->NewStringUTF("{\"ok\":true}");
    }
    std::mutex waitMutex;
    std::condition_variable cv;
    bool done = false;
    client->EndCall(lobbyId, [&] {
        std::lock_guard<std::mutex> w(waitMutex);
        done = true;
        cv.notify_one();
    });
    {
        std::unique_lock<std::mutex> w(waitMutex);
        cv.wait_for(w, std::chrono::seconds(8), [&] { return done; });
    }
    client->LeaveLobby(lobbyId, [](discordpp::ClientResult) {});
    {
        std::lock_guard<std::mutex> q(g_eventMutex);
        g_callStatus = "Disconnected";
    }
    return env->NewStringUTF("{\"ok\":true}");
}

extern "C" JNIEXPORT jboolean JNICALL
JNI_FN(nativeSetCallMuted)(JNIEnv* /*env*/, jobject /*thiz*/, jboolean muted) {
    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (!g_call) return JNI_FALSE;
    g_call->SetSelfMute(muted == JNI_TRUE);
    g_callMuted = muted == JNI_TRUE;
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
JNI_FN(nativeSetCallDeafened)(JNIEnv* /*env*/, jobject /*thiz*/, jboolean deafened) {
    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (!g_call) return JNI_FALSE;
    g_call->SetSelfDeaf(deafened == JNI_TRUE);
    g_callDeafened = deafened == JNI_TRUE;
    if (deafened == JNI_TRUE) g_callMuted = true;
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativePollCallState)(JNIEnv* env, jobject /*thiz*/) {
    std::string status;
    std::string error;
    bool muted = false;
    bool deafened = false;
    uint64_t lobbyId = 0;
    uint64_t selfId = 0;
    std::string participantsJson = "[]";
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        muted = g_callMuted;
        deafened = g_callDeafened;
        lobbyId = g_callLobbyId;
        if (g_client) {
            auto user = g_client->GetCurrentUserV2();
            if (user.has_value()) selfId = user->Id();
        }
        if (g_call) {
            status = discordpp::EnumToString(g_call->GetStatus());
            muted = g_call->GetSelfMute();
            deafened = g_call->GetSelfDeaf();
            g_callMuted = muted;
            g_callDeafened = deafened;
            participantsJson = "[";
            bool first = true;
            for (uint64_t participantId : g_call->GetParticipants()) {
                std::string name;
                if (g_client) {
                    auto user = g_client->GetUser(participantId);
                    if (user.has_value()) {
                        name = user->DisplayName().empty() ? user->Username() : user->DisplayName();
                    }
                }
                bool speaking = false;
                {
                    std::lock_guard<std::mutex> q(g_eventMutex);
                    auto found = g_speaking.find(participantId);
                    speaking = found != g_speaking.end() && found->second;
                }
                if (!first) participantsJson += ",";
                first = false;
                participantsJson += std::string("{\"id\":\"") + std::to_string(participantId) +
                    "\",\"name\":\"" + jsonEscape(name) +
                    "\",\"speaking\":" + (speaking ? "true" : "false") + "}";
            }
            participantsJson += "]";
        }
    }
    bool selfSpeaking = false;
    uint64_t connectedAtMs = 0;
    {
        std::lock_guard<std::mutex> q(g_eventMutex);
        if (status.empty()) status = g_callStatus;
        error = g_callError;
        connectedAtMs = g_callConnectedAtMs;
        if (selfId != 0) {
            auto found = g_speaking.find(selfId);
            selfSpeaking = found != g_speaking.end() && found->second;
        }
    }
    if (muted || deafened) selfSpeaking = false;
    std::string json = std::string("{\"status\":\"") + jsonEscape(status) +
        "\",\"muted\":" + (muted ? "true" : "false") +
        ",\"deafened\":" + (deafened ? "true" : "false") +
        ",\"speaking\":" + (selfSpeaking ? "true" : "false") +
        ",\"selfId\":\"" + std::to_string(selfId) +
        "\",\"connectedAtMs\":" + std::to_string(connectedAtMs) +
        ",\"lobbyId\":\"" + std::to_string(lobbyId) +
        "\",\"participants\":" + participantsJson +
        ",\"error\":\"" + jsonEscape(error) + "\"}";
    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativeSetJoinableActivity)(JNIEnv* env, jobject /*thiz*/,
                                  jstring details, jstring state,
                                  jstring partyId, jstring joinSecret,
                                  jint partySize, jint partyMax) {
    const std::string detailsStr = jstringToStd(env, details);
    const std::string stateStr = jstringToStd(env, state);
    const std::string party = jstringToStd(env, partyId);
    const std::string secret = jstringToStd(env, joinSecret);
    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) return env->NewStringUTF("{\"ok\":false,\"error\":\"Discord isn't ready yet\"}");
    discordpp::Activity activity;
    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetName("Rift");
    if (!detailsStr.empty()) activity.SetDetails(detailsStr);
    if (!stateStr.empty()) activity.SetState(stateStr);
    discordpp::ActivityTimestamps timestamps;
    timestamps.SetStart(static_cast<uint64_t>(time(nullptr)) * 1000);
    activity.SetTimestamps(timestamps);
    if (!party.empty() && !secret.empty()) {
        discordpp::ActivityParty partyObj;
        partyObj.SetId(party);
        partyObj.SetCurrentSize(partySize < 1 ? 1 : partySize);
        partyObj.SetMaxSize(partyMax < 2 ? 2 : partyMax);
        activity.SetParty(partyObj);
        discordpp::ActivitySecrets secrets;
        secrets.SetJoin(secret);
        activity.SetSecrets(secrets);
        activity.SetSupportedPlatforms(invitePlatforms());
    }
    std::mutex waitMutex;
    std::condition_variable cv;
    bool done = false;
    bool ok = false;
    std::string error;
    client->UpdateRichPresence(std::move(activity), [&](const discordpp::ClientResult& result) {
        ok = result.Successful();
        error = result.Successful() ? "" : result.Error();
        std::lock_guard<std::mutex> w(waitMutex);
        done = true;
        cv.notify_one();
    });
    {
        std::unique_lock<std::mutex> w(waitMutex);
        cv.wait_for(w, std::chrono::seconds(15), [&] { return done; });
    }
    if (!done) return env->NewStringUTF("{\"ok\":false,\"error\":\"Presence timed out\"}");
    if (!ok) {
        std::string json = std::string("{\"ok\":false,\"error\":\"") + jsonEscape(error) + "\"}";
        return env->NewStringUTF(json.c_str());
    }
    return env->NewStringUTF("{\"ok\":true}");
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativeSendActivityInvite)(JNIEnv* env, jobject /*thiz*/, jstring userId, jstring content) {
    const std::string idStr = jstringToStd(env, userId);
    const std::string text = jstringToStd(env, content);
    uint64_t uid = 0;
    try { uid = std::stoull(idStr); } catch (...) {
        return env->NewStringUTF("{\"ok\":false,\"error\":\"Bad friend\"}");
    }
    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) return env->NewStringUTF("{\"ok\":false,\"error\":\"Discord isn't ready yet\"}");
    {
        std::lock_guard<std::mutex> lock(g_inviteMutex);
        g_inviteDone = false;
        g_inviteOk = false;
        g_inviteError.clear();
    }
    client->SendActivityInvite(uid, text, [](discordpp::ClientResult result) {
        std::lock_guard<std::mutex> lock(g_inviteMutex);
        g_inviteOk = result.Successful();
        g_inviteError = result.Successful() ? "" : result.Error();
        g_inviteDone = true;
        g_inviteCv.notify_one();
    });
    std::unique_lock<std::mutex> lock(g_inviteMutex);
    g_inviteCv.wait_for(lock, std::chrono::seconds(15), [] { return g_inviteDone; });
    if (!g_inviteDone) return env->NewStringUTF("{\"ok\":false,\"error\":\"Invite timed out\"}");
    if (!g_inviteOk) {
        std::string json = std::string("{\"ok\":false,\"error\":\"") + jsonEscape(g_inviteError) + "\"}";
        return env->NewStringUTF(json.c_str());
    }
    return env->NewStringUTF("{\"ok\":true}");
}

extern "C" JNIEXPORT jobjectArray JNICALL
JNI_FN(nativePollInvites)(JNIEnv* env, jobject /*thiz*/) {
    std::vector<std::string> lines;
    {
        std::lock_guard<std::mutex> lock(g_eventMutex);
        lines.swap(g_inviteEvents);
    }
    return toJavaArray(env, lines);
}

extern "C" JNIEXPORT jobjectArray JNICALL
JNI_FN(nativePollJoinSecrets)(JNIEnv* env, jobject /*thiz*/) {
    std::vector<std::string> lines;
    {
        std::lock_guard<std::mutex> lock(g_eventMutex);
        lines.swap(g_joinSecrets);
    }
    return toJavaArray(env, lines);
}

extern "C" JNIEXPORT jstring JNICALL
JNI_FN(nativeAcceptActivityInvite)(JNIEnv* env, jobject /*thiz*/, jstring messageIdStr) {
    const std::string idStr = jstringToStd(env, messageIdStr);
    uint64_t messageId = 0;
    try { messageId = std::stoull(idStr); } catch (...) {
        return env->NewStringUTF("{\"ok\":false,\"error\":\"Bad invite\"}");
    }
    std::shared_ptr<discordpp::Client> client;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        client = g_client;
    }
    if (!client) return env->NewStringUTF("{\"ok\":false,\"error\":\"Discord isn't ready yet\"}");
    discordpp::ActivityInvite invite;
    {
        std::lock_guard<std::mutex> lock(g_eventMutex);
        auto found = g_storedInvites.find(messageId);
        if (found == g_storedInvites.end()) {
            return env->NewStringUTF("{\"ok\":false,\"error\":\"Invite is no longer available\"}");
        }
        invite = found->second;
    }
    std::mutex waitMutex;
    std::condition_variable cv;
    bool done = false;
    bool ok = false;
    std::string error;
    std::string joinSecret;
    client->AcceptActivityInvite(invite, [&](discordpp::ClientResult result, std::string secret) {
        ok = result.Successful();
        error = result.Successful() ? "" : result.Error();
        joinSecret = std::move(secret);
        std::lock_guard<std::mutex> w(waitMutex);
        done = true;
        cv.notify_one();
    });
    {
        std::unique_lock<std::mutex> w(waitMutex);
        cv.wait_for(w, std::chrono::seconds(15), [&] { return done; });
    }
    if (!done) return env->NewStringUTF("{\"ok\":false,\"error\":\"Invite accept timed out\"}");
    if (!ok) {
        std::string json = std::string("{\"ok\":false,\"error\":\"") + jsonEscape(error) + "\"}";
        return env->NewStringUTF(json.c_str());
    }
    std::string json = std::string("{\"ok\":true,\"joinSecret\":\"") + jsonEscape(joinSecret) + "\"}";
    return env->NewStringUTF(json.c_str());
}
