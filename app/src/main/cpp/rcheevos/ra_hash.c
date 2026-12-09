/*
 * Rift: fd-based rc_hash driver. Android gives us content:// URIs, not
 * paths, so files are read through descriptors: the main file from the
 * fd passed in, and companion files (cue tracks, gdi tracks) through a
 * callback into Kotlin (RaHashNative.FileOpener) that finds the sibling
 * document and returns a detached fd.
 */
#include "ra_hash.h"

#include "rc_hash.h"

#include <android/log.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#define TAG "RaHashNative"

/* Hashing runs one game at a time per thread; the filereader callbacks
 * only get a path, so the per-call context lives here. */
static __thread int t_primary_fd = -1;
static __thread const char* t_primary_path = NULL;
static __thread ra_hash_open_sibling_fn t_open_sibling = NULL;
static __thread void* t_ctx = NULL;

static void* ra_file_open(const char* path)
{
  int fd = -1;
  FILE* f;

  if (path && t_primary_path && strcmp(path, t_primary_path) == 0) {
    fd = dup(t_primary_fd);
    if (fd >= 0)
      lseek(fd, 0, SEEK_SET);
  } else if (path && t_open_sibling) {
    fd = t_open_sibling(t_ctx, path);
  }

  if (fd < 0)
    return NULL;

  f = fdopen(fd, "rb");
  if (!f) {
    close(fd);
    return NULL;
  }
  return f;
}

static void ra_file_seek(void* handle, int64_t offset, int origin)
{
  fseeko((FILE*)handle, (off_t)offset, origin);
}

static int64_t ra_file_tell(void* handle)
{
  return (int64_t)ftello((FILE*)handle);
}

static size_t ra_file_read(void* handle, void* buffer, size_t requested_bytes)
{
  return fread(buffer, 1, requested_bytes, (FILE*)handle);
}

static void ra_file_close(void* handle)
{
  fclose((FILE*)handle);
}

static void ra_verbose(const char* message, const rc_hash_iterator_t* iterator)
{
  (void)iterator;
  __android_log_print(ANDROID_LOG_DEBUG, TAG, "%s", message);
}

static void ra_error(const char* message, const rc_hash_iterator_t* iterator)
{
  (void)iterator;
  __android_log_print(ANDROID_LOG_WARN, TAG, "%s", message);
}

int ra_hash_generate_fd(int fd, uint32_t console_id, const char* display_path,
                        ra_hash_open_sibling_fn open_sibling, void* ctx, char hash[33])
{
  rc_hash_iterator_t iterator;
  int result;

  if (fd < 0 || !display_path || !hash)
    return 0;

  t_primary_fd = fd;
  t_primary_path = display_path;
  t_open_sibling = open_sibling;
  t_ctx = ctx;

  memset(&iterator, 0, sizeof(iterator));
  rc_hash_initialize_iterator(&iterator, display_path, NULL, 0);
  iterator.callbacks.verbose_message = ra_verbose;
  iterator.callbacks.error_message = ra_error;
  iterator.callbacks.filereader.open = ra_file_open;
  iterator.callbacks.filereader.seek = ra_file_seek;
  iterator.callbacks.filereader.tell = ra_file_tell;
  iterator.callbacks.filereader.read = ra_file_read;
  iterator.callbacks.filereader.close = ra_file_close;

  hash[0] = '\0';
  result = rc_hash_generate(hash, console_id, &iterator);
  rc_hash_destroy_iterator(&iterator);

  t_primary_fd = -1;
  t_primary_path = NULL;
  t_open_sibling = NULL;
  t_ctx = NULL;

  return result;
}
