// =====================================================================
// discord_jni.cpp — JNI glue for the Discord Social SDK (SCAFFOLD ONLY)
// =====================================================================
// DO NOT COMPILE YET. This file is a scaffold: it needs
//   1. the Discord Social SDK headers + prebuilt .so (downloaded from
//      the Developer Portal after enabling the Social SDK — see
//      DISCORD_SETUP_0.4.3.md, steps 4-5), and
//   2. the Android NDK installed, and
//   3. an externalNativeBuild / CMake block in app/build.gradle.kts
//      pointing at app/src/main/cpp/CMakeLists.txt.
// None of those exist in this environment, and this file is NOT wired
// into the Gradle build — it cannot break a build that never invokes
// it. When the SDK is in place, the only edits this file should need
// are the exact accessor names on RelationshipHandle/UserHandle —
// verify them against the discordpp.h shipped with your SDK version
// (marked VERIFY below) — plus the client-ID plumbing for the OAuth2
// token exchange (see nativeInit's comment).
//
// What it does, once built:
//   nativeInit            -> discordpp::Client::Create + SetApplicationId
//   nativeGetRelationships-> Client::GetRelationships(), one JSON object
//                            per relationship (parsed by
//                            DiscordSocial.parseFriend on the Kotlin side)
//   nativeSetActivity     -> Client::UpdateRichPresence ("Playing on Rift")
//   nativeShutdown        -> destroys the client
//
// The Kotlin side (data/DiscordSocial.kt) NEVER calls these when the
// library is absent — DiscordNative.nativeAvailable guards every call
// — so the app runs fully unlinked until this .so exists.
//
// SDK version this scaffold targets: Discord Social SDK 1.11.24259
// (2026-11-17). Android 7.0+ (API 24), C++20. discordpp.h is a
// header-only wrapper over the C API in the shared library: exactly
// one translation unit must #define DISCORDPP_IMPLEMENTATION before
// including it — this file is that unit.
// =====================================================================

#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"

#include <jni.h>
#include <cstdio>
#include <ctime>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

// The Kotlin declarations live in a private object nested in an object:
//   com.overclocked.launcher.data.DiscordSocial$DiscordNative
// In JNI names the '$' is encoded as _00024.
#define JNI_FN(name) \
    Java_com_overclocked_launcher_data_DiscordSocial_00024DiscordNative_##name

namespace {

// One client for the life of the process. discordpp::Client is not
// documented as thread-safe for concurrent calls, so every use goes
// through this mutex.
std::shared_ptr<discordpp::Client> g_client;
std::mutex g_clientMutex;

std::string jstringToStd(JNIEnv* env, jstring s) {
    if (s == nullptr) return {};
    const char* chars = env->GetStringUTFChars(s, nullptr);
    std::string out(chars != nullptr ? chars : "");
    if (chars != nullptr) env->ReleaseStringUTFChars(s, chars);
    return out;
}

// Minimal JSON string escaping — the payload is display names and
// activity strings, so quotes / backslashes / control chars must not
// break the Kotlin-side parser. (The SDK ships no JSON helper.)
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

} // namespace

jint JNI_OnLoad(JavaVM* vm, void* /*reserved*/) {
    // No per-VM setup needed: the client is created lazily in
    // nativeInit and destroyed in nativeShutdown.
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
        return JNI_FALSE; // client ID must be a numeric Discord app ID
    }

    std::lock_guard<std::mutex> lock(g_clientMutex);
    if (g_client) return JNI_TRUE; // already initialized

    auto client = std::make_shared<discordpp::Client>();
    client->SetApplicationId(appId);
    client->AddLogCallback([](auto message, auto severity) {
        // Route SDK logs to logcat via __android_log_print if you need
        // them; kept silent by default so a chatty SDK doesn't spam.
        (void)message;
        (void)severity;
    }, discordpp::LoggingSeverity::Warning);

    // NOTE — authentication is deliberately NOT done here. Linking is
    // a two-step flow owned by the Kotlin side:
    //   1. DiscordSocial.beginLink() opens the OAuth2 authorize URL
    //      in the browser (PKCE code challenge is created by the SDK
    //      via Client::CreateAuthorizationCodeVerifier when the
    //      authorize step runs through the SDK — see the
    //      "Getting Started with C++" guide).
    //   2. The returned code is exchanged with Client::GetToken()
    //      (PKCE — no client secret in the app), then
    //      Client::UpdateToken() + Client::Connect().
    // Until that flow is wired, the client exists but stays
    // unauthenticated, so GetRelationships() returns nothing and
    // refreshFriends() is a no-op. Do NOT shortcut this by embedding
    // the client secret or calling the token endpoint from the app.
    //
    // Android 1.10+ shortcut worth knowing: Rich Presence alone can
    // be published WITHOUT OAuth via the unauthenticated RPC transport
    // (the installed Discord Android app must be signed in). That
    // covers setOwnActivity() even before linking is finished — see
    // DISCORD_SETUP_0.4.3.md step 7.

    g_client = std::move(client);
    return JNI_TRUE;
}

extern "C" JNIEXPORT jobjectArray JNICALL
JNI_FN(nativeGetRelationships)(JNIEnv* env, jobject /*thiz*/) {
    std::vector<std::string> lines;
    {
        std::lock_guard<std::mutex> lock(g_clientMutex);
        if (g_client) {
            // VERIFY against the discordpp.h shipped with your SDK
            // version: RelationshipHandle/UserHandle accessor names.
            // Expected shape (Social SDK 1.11):
            //   client->GetRelationships() -> vector<RelationshipHandle>
            //   handle.GetUser()            -> UserHandle
            //   user.GetId() / GetUsername() / GetAvatarUrl()
            //   handle.GetType()            -> RelationshipType (Friend
            //                                  vs GameFriend vs Blocked)
            //   user presence: the relationship's user object carries
            //   status + current activity where the SDK exposes it.
            for (const auto& rel : g_client->GetRelationships()) {
                if (rel.GetType() != discordpp::RelationshipType::Friend) continue;
                auto user = rel.GetUser();
                std::string line = std::string("{\"id\":\"") +
                    std::to_string(user.GetId()) +
                    "\",\"username\":\"" + jsonEscape(user.GetUsername()) +
                    "\",\"avatar\":\"" + jsonEscape(user.GetAvatarUrl()) +
                    "\",\"status\":\"" + jsonEscape(user.GetStatus()) +
                    "\",\"activity\":\"" + jsonEscape(user.GetActivityName()) +
                    "\",\"activityDetails\":\"" + jsonEscape(user.GetActivityDetails()) + "\"}";
                lines.push_back(std::move(line));
            }
        }
    }

    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray out = env->NewObjectArray(
        static_cast<jsize>(lines.size()), stringClass, nullptr);
    for (jsize i = 0; i < static_cast<jsize>(lines.size()); ++i) {
        env->SetObjectArrayElement(out, i, env->NewStringUTF(lines[i].c_str()));
    }
    return out;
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
    activity.SetDetails(detailsStr);
    activity.SetState(stateStr);
    // Timestamps: start = now, so Discord shows elapsed play time.
    // VERIFY: SetTimestamps takes (start, end) epoch seconds in the
    // shipped discordpp.h — confirm the parameter order.
    activity.SetTimestamps(
        static_cast<uint64_t>(time(nullptr)), 0);

    g_client->UpdateRichPresence(activity, [](const discordpp::ClientResult& result) {
        // Fire-and-forget: a failed presence update must not surface
        // to the user. Log it here if you need diagnostics.
        (void)result;
    });
}

extern "C" JNIEXPORT void JNICALL
JNI_FN(nativeShutdown)(JNIEnv* /*env*/, jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_clientMutex);
    g_client.reset();
}
