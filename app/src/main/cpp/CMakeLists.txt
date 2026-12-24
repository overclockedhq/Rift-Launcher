# Rift native code.
#
# Builds:
#   - ra_hash: rcheevos rc_hash (vendored subset) + Rift's fd/JNI wrapper
#   - discord_social: live Discord Social SDK glue from discord_jni.cpp
#
# libdiscord_social.so is always built from the current JNI glue. The
# older B73 prebuilt library is not packaged: it can log in, but it
# does not export the 0.6 calling and invite methods
# (nativeCreateOrJoinLobby, nativeStartCall, nativePollInvites).
cmake_minimum_required(VERSION 3.22.1)
project("rift_native" C CXX)

# ---- RetroAchievements hashing (libra_hash.so) ----
set(RC_DIR "${CMAKE_CURRENT_SOURCE_DIR}/rcheevos")
add_library(ra_hash SHARED
    ra_hash_jni.c
    ${RC_DIR}/ra_hash.c
    ${RC_DIR}/src/hash/rc_hash.c
    ${RC_DIR}/src/hash/rc_hash_disc.c
    ${RC_DIR}/src/hash/rc_hash_rom.c
    ${RC_DIR}/src/hash/rc_cdreader.c
    ${RC_DIR}/src/util/md5.c
    ${RC_DIR}/src/util/rc_compat.c
    ${RC_DIR}/src/util/rc_util.c
)
target_include_directories(ra_hash PRIVATE ${RC_DIR}/include ${RC_DIR}/src ${RC_DIR})
target_compile_definitions(ra_hash PRIVATE RC_HASH_NO_ZIP RC_HASH_NO_ENCRYPTED)
target_link_libraries(ra_hash log)

# ---- Discord Social SDK glue (libdiscord_social.so) ----
# Always compile the current glue. Do not gate this target on a string
# search: Gradle already stops packaging the old prebuilt once
# discord_jni.cpp is the live glue, and a stale CMake cache from before
# that change can otherwise ship an APK with no libdiscord_social.so.
file(READ "${CMAKE_CURRENT_SOURCE_DIR}/discord_jni.cpp" RIFT_DISCORD_GLUE)
foreach(RIFT_NEEDED_JNI
        nativePollAuthState
        nativeCreateOrJoinLobby
        nativeStartCall
        nativePollInvites)
    string(FIND "${RIFT_DISCORD_GLUE}" "${RIFT_NEEDED_JNI}" RIFT_HAS_JNI)
    if(RIFT_HAS_JNI EQUAL -1)
        message(FATAL_ERROR
            "discord_jni.cpp is missing ${RIFT_NEEDED_JNI}. "
            "libdiscord_social.so must support full SDK login and 0.6 calling.")
    endif()
endforeach()
find_package(discord_partner_sdk REQUIRED CONFIG)
add_library(discord_social SHARED discord_jni.cpp)
target_link_libraries(discord_social discord_partner_sdk::discord_partner_sdk android log)
target_compile_features(discord_social PRIVATE cxx_std_20)
