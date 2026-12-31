# Runtime Linux

## Pemasangan
- Sumber: Ubuntu Base 26.04.1 dari cdimage.ubuntu.com (`arm64` atau `armhf`).
- Verifikasi: SHA-256 dari `SHA256SUMS` lewat HTTPS. Tanda tangan GPG belum diperiksa.
- Ekstraksi ke folder sementara, lalu diganti nama setelah berhasil.
- Lokasi: `files/linux/ubuntu/26.04/<arsitektur>` di penyimpanan privat aplikasi.

## Pembaruan
- Rootfs tidak pernah diganti otomatis.
- Paket diperbarui dari dalam Ubuntu: `apt-get update && apt-get -y upgrade`.
- Pasang ulang: "Hapus Ubuntu" lalu "Pasang Ubuntu". Semua data di dalam rootfs hilang.
- Menghapus aplikasi juga menghapus rootfs.

## Kebutuhan
- Izin: hanya `INTERNET`. Tidak perlu root atau izin penyimpanan.
- Ruang: pemasangan ditolak jika ruang kosong kurang dari 500 MB (batas aman, bukan ukuran terukur).
- Memori dan baterai: belum diukur (Tahap 6).

## Batasan
- PRoot bukan mesin virtual; kernel tetap milik Android.
- `root` di dalam Ubuntu bersifat semu.
- Perintah dijalankan satu per satu, tanpa masukan interaktif (pakai `-y` pada apt).
- DNS diisi `8.8.8.8` dan `1.1.1.1` jika belum dikonfigurasi.
- PRoot (GPL-2.0) diambil dari repositori Termux saat build.
