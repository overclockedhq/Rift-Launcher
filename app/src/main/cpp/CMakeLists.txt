# Rift native code (B74 rebuild).
#
# INTERIM FILE: the B73 CMakeLists.txt that Christopher sent replaces
# this one verbatim. Until then this builds:
#   - ra_hash: rcheevos rc_hash (vendored subset) + Rift's fd/JNI wrapper
#   - discord_social: only when discord_jni.cpp is the B73 glue (it
#     defines nativePollAuthState); otherwise Gradle packages the B73
#     prebuilt libdiscord_social.so instead.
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
file(READ "${CMAKE_CURRENT_SOURCE_DIR}/discord_jni.cpp" RIFT_DISCORD_GLUE)
string(FIND "${RIFT_DISCORD_GLUE}" "nativePollAuthState" RIFT_HAS_B73_GLUE)
if(NOT RIFT_HAS_B73_GLUE EQUAL -1)
    find_package(discord_partner_sdk REQUIRED CONFIG)
    add_library(discord_social SHARED discord_jni.cpp)
    target_link_libraries(discord_social discord_partner_sdk::discord_partner_sdk android log)
    target_compile_features(discord_social PRIVATE cxx_std_20)
endif()
