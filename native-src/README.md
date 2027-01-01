# Mesin terowongan (tahap 2)

Status: **belum aktif**. Gradle tidak mengompilasi folder ini, jadi APK tetap bisa dibuild.
Tanpa library `localclone_tunnel`, VPN menolak menyala dan memberi pesan di layar.

Untuk mengaktifkan:
1. Ambil sumber hev-socks5-tunnel (https://github.com/heiher/hev-socks5-tunnel) pada tag yang sudah dipastikan.
2. Kompilasi untuk arm64-v8a, armeabi-v7a, dan x86_64 dengan NDK, lalu link `tunnel_jni.c` ke dalam
   `liblocalclone_tunnel.so`.
3. Letakkan `.so` di `app/src/main/jniLibs/<abi>/` dan tambahkan konfigurasi CMake/ndk di `app/build.gradle.kts`.
4. Build di GitHub Actions, lalu tes dengan server SOCKS5 sungguhan.

Catatan: langkah 2 dan 3 belum saya verifikasi. Ini bagian yang paling rawan saat build.
