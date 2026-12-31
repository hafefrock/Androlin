# Pembangunan dan Pemasangan

## Membangun APK (GitHub Actions)
1. Push ke repo, atau buka Actions → `build` → Run workflow.
2. Workflow menjalankan tes Rust, membangun pustaka `arm64-v8a` dan `armeabi-v7a`, mengambil PRoot, lalu membuat APK debug.
3. Unduh artefak `androlin-debug`, ekstrak, pasang APK.

Android Studio tidak diperlukan.

## Memasang
- Android 8.0 (API 26) atau lebih baru.
- Izinkan pemasangan dari sumber tidak dikenal.
- Kunci debug dapat berbeda tiap build. Jika ditolak, hapus versi lama; rootfs dan berkas bersama ikut terhapus.

## Batasan perangkat yang diketahui
- Perangkat tanpa ABI 32-bit tidak dapat memakai pustaka `armeabi-v7a` atau rootfs `armhf` dari aplikasi ini.
- Android dapat menghentikan aplikasi di latar belakang, sehingga sesi terminal mati.
- Daftar perangkat yang didukung belum ada; lihat `pengujian.md`.
- Cadangan otomatis Android dimatikan (`allowBackup=false`); simpan berkas penting di luar aplikasi. Transfer antarperangkat pada Android 12+ belum diatur terpisah.
- Runtime Linux: lihat `runtime.md`.
