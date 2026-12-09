# =====================================================================
# CMakeLists.txt — Discord Social SDK native glue (SCAFFOLD ONLY)
# =====================================================================
# NOT wired into the build. app/build.gradle.kts has NO
# externalNativeBuild block, and this file is never invoked until the
# coordinator adds one. It cannot break a build that never runs it.
#
# When the SDK is ready, the wiring is:
#   1. Install the Android NDK (see DISCORD_SETUP_0.4.3.md step 5).
#   2. In app/build.gradle.kts, inside the android { } block:
#        externalNativeBuild {
#            cmake {
#                path = file("src/main/cpp/CMakeLists.txt")
#                version = "3.22.1"   // or the NDK's bundled CMake
#            }
#        }
#   3. Set DISCORD_SOCIAL_SDK_DIR (below) to the unpacked SDK.
# =====================================================================

cmake_minimum_required(VERSION 3.22.1)

project("discord_social")

# ------------------------------------------------------------------
# PLACEHOLDER — edit this path after downloading the SDK.
# The Social SDK is downloaded from the Discord Developer Portal
# (Dev Portal -> your app -> Discord Social SDK -> Downloads), NOT
# from public GitHub. Unpack it somewhere stable and point this at
# the folder that contains the platform subfolders.
# Expected layout inside the SDK (verify after download — folder
# names differ slightly between SDK versions):
#   <SDK>/
#     include/discordpp.h            <- C++ header (header-only wrapper)
#     lib/android/arm64-v8a/libdiscord_social.so
#     lib/android/armeabi-v7a/libdiscord_social.so
#     lib/android/x86_64/libdiscord_social.so
# If your download lays the .so out differently, adjust the
# IMPORTED_LOCATION line below to match — that is the only line that
# depends on the SDK's on-disk layout.
# ------------------------------------------------------------------
set(DISCORD_SOCIAL_SDK_DIR
    "${CMAKE_CURRENT_SOURCE_DIR}/../../../../discord-social-sdk"
    CACHE PATH "Unpacked Discord Social SDK root (see DISCORD_SETUP_0.4.3.md step 4)")

add_library(discord_social SHARED discord_jni.cpp)

target_include_directories(discord_social PRIVATE
    "${DISCORD_SOCIAL_SDK_DIR}/include"
)

# The prebuilt Social SDK shared library for this ABI. CMake picks
# the right ABI folder via ANDROID_ABI at configure time.
add_library(discordpp SHARED IMPORTED)
set_target_properties(discordpp PROPERTIES IMPORTED_LOCATION
    "${DISCORD_SOCIAL_SDK_DIR}/lib/android/${ANDROID_ABI}/libdiscord_social.so")

target_link_libraries(discord_social
    discordpp
    android
    log
)

# C++20 is required by the Social SDK (discordpp.h uses it).
target_compile_features(discord_social PRIVATE cxx_std_20)
