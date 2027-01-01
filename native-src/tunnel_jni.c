/*
 * Jembatan JNI ke mesin terowongan (tun2socks / hev-socks5-tunnel).
 * File ini BELUM dikompilasi oleh gradle. Baca native-src/README.md untuk langkah aktivasinya.
 */
#include <jni.h>

/* Fungsi dari mesin terowongan. Nama ini mengikuti hev-socks5-tunnel. */
extern int hev_socks5_tunnel_main_from_str(const unsigned char *config_str,
                                           unsigned int config_len, int tun_fd);
extern void hev_socks5_tunnel_quit(void);

JNIEXPORT jint JNICALL
Java_id_local_clone_TunnelNative_start(JNIEnv *env, jobject thiz, jstring config, jint fd) {
    const char *c = (*env)->GetStringUTFChars(env, config, NULL);
    jsize len = (*env)->GetStringUTFLength(env, config);
    int r = hev_socks5_tunnel_main_from_str((const unsigned char *)c, (unsigned int)len, fd);
    (*env)->ReleaseStringUTFChars(env, config, c);
    return r;
}

JNIEXPORT void JNICALL
Java_id_local_clone_TunnelNative_stop(JNIEnv *env, jobject thiz) {
    hev_socks5_tunnel_quit();
}
