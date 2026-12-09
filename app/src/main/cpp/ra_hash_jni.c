/*
 * Rift: JNI entry for RetroAchievements hashing.
 * Kotlin side: com.overclocked.launcher.data.RaHashNative
 *   private external fun nativeGenerateHash(fd: Int, consoleId: Int,
 *       displayPath: String, opener: FileOpener): String?
 * FileOpener.openFile(path: String): Int returns a detached fd or -1.
 */
#include <jni.h>
#include <unistd.h>

#include "rcheevos/ra_hash.h"

typedef struct {
  JNIEnv* env;
  jobject opener;
  jmethodID open_file;
} ra_opener_ctx;

static int ra_open_sibling(void* ctx_ptr, const char* path)
{
  ra_opener_ctx* ctx = (ra_opener_ctx*)ctx_ptr;
  JNIEnv* env = ctx->env;
  jstring jpath;
  jint fd;

  if (!ctx->opener || !ctx->open_file)
    return -1;

  jpath = (*env)->NewStringUTF(env, path);
  if (!jpath)
    return -1;
  fd = (*env)->CallIntMethod(env, ctx->opener, ctx->open_file, jpath);
  (*env)->DeleteLocalRef(env, jpath);
  if ((*env)->ExceptionCheck(env)) {
    (*env)->ExceptionClear(env);
    return -1;
  }
  return (int)fd;
}

JNIEXPORT jstring JNICALL
Java_com_overclocked_launcher_data_RaHashNative_nativeGenerateHash(
    JNIEnv* env, jobject thiz, jint fd, jint console_id, jstring display_path, jobject opener)
{
  char hash[33];
  const char* path;
  ra_opener_ctx ctx;
  int ok;
  (void)thiz;

  if (fd < 0 || !display_path)
    return NULL;

  ctx.env = env;
  ctx.opener = opener;
  ctx.open_file = NULL;
  if (opener) {
    jclass cls = (*env)->GetObjectClass(env, opener);
    ctx.open_file = (*env)->GetMethodID(env, cls, "openFile", "(Ljava/lang/String;)I");
    (*env)->DeleteLocalRef(env, cls);
    if ((*env)->ExceptionCheck(env)) {
      (*env)->ExceptionClear(env);
      ctx.open_file = NULL;
    }
  }

  path = (*env)->GetStringUTFChars(env, display_path, NULL);
  if (!path)
    return NULL;
  ok = ra_hash_generate_fd((int)fd, (uint32_t)console_id, path, ra_open_sibling, &ctx, hash);
  (*env)->ReleaseStringUTFChars(env, display_path, path);

  return ok && hash[0] ? (*env)->NewStringUTF(env, hash) : NULL;
}
