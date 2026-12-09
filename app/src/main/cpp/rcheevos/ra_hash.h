/*
 * Rift: fd-based wrapper around rcheevos rc_hash (rebuilt for B74 from
 * the B73 libra_hash.so exports: ra_hash_generate_fd plus the JNI entry).
 */
#ifndef RA_HASH_H
#define RA_HASH_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/* Opens a sibling file (a .bin next to a .cue, a .gdi track) by the path
 * rc_hash asks for. Returns a file descriptor the caller then owns, or -1. */
typedef int (*ra_hash_open_sibling_fn)(void* ctx, const char* path);

/* Hashes the game behind [fd] (not taken over; it is dup'd as needed) for
 * RetroAchievements console [console_id]. [display_path] must end in the
 * real file name so rc_hash picks the right reader by extension.
 * Writes 32 hex chars + NUL into [hash]. Returns non-zero on success. */
int ra_hash_generate_fd(int fd, uint32_t console_id, const char* display_path,
                        ra_hash_open_sibling_fn open_sibling, void* ctx, char hash[33]);

#ifdef __cplusplus
}
#endif

#endif
