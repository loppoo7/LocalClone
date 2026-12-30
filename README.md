# Local Clone

Aplikasi Android untuk menyalin APK dari aplikasi yang sudah terpasang di HP
(tanpa download dari luar) lalu memasangnya ke work profile.

## Cara build
1. Buka folder ini di Android Studio (Ladybug atau lebih baru).
2. Build > Build APK(s). Minimal Android 9 (API 28).

## Cara memakai
1. Buat work profile (Pengaturan > Keamanan > Work profile), atau lewat adb.
2. Pasang aplikasi ini di profil pemilik.
3. Pilih aplikasi di daftar, lalu tekan "Pasang".
4. Konfirmasi di layar sistem Android.

## Batasan penting
- Instalasi ke profil lain hanya berjalan penuh jika aplikasi ini adalah profile owner
  dan memiliki izin INTERACT_ACROSS_USERS (biasanya hanya untuk aplikasi sistem atau
  yang di-provision perangkat). Tanpa itu, instalasi bisa gagal atau hanya masuk ke profil pemilik.
- Data tiap profil terpisah, jadi nama paket yang sama tetap bisa berjalan berdampingan.
- Aplikasi seperti WhatsApp melarang penggunaan akun ganda di satu perangkat menurut syarat layanannya.
