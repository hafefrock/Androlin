# GUI Linux (eksperimen, Tahap 7)

## Pilihan yang dipertimbangkan
| Pendekatan | Kelebihan | Kekurangan |
|---|---|---|
| Xtigervnc + noVNC di WebView | Semua paket dari Ubuntu; tanpa kode native baru | Lambat untuk video; tanpa akselerasi GPU; input lewat browser |
| Xtigervnc + penampil VNC sendiri | Input dan skala lebih terkendali | Protokol VNC harus diimplementasikan |
| Server X native (seperti Termux:X11) | Lebih cepat | Perlu porting server X ke NDK; pekerjaan besar |
| Kompositor Wayland di aplikasi | Cocok untuk aplikasi modern | Perlu kompositor, jembatan Surface dan input; X11 butuh XWayland |

Penilaian ini dari pertimbangan teknis, belum dari pengukuran perbandingan.

Purwarupa memakai pilihan pertama. Wayland ditunda: kompositor harus berjalan di sisi Android dan tidak tersedia otomatis lewat PRoot.

## Arsitektur
    xterm -> Xtigervnc :7 (127.0.0.1:5907) -> websockify/noVNC (127.0.0.1:6087) -> WebView
Skrip `assets/gui.sh` dijalankan di sesi terminal biasa, jadi log terlihat di `>_` dan ^C menghentikannya.

## Keamanan
- Hanya mendengarkan di `127.0.0.1`.
- Sandi acak 8 karakter tiap kali mulai. Autentikasi VNC lemah, dan aplikasi lain di perangkat bisa mencoba terhubung.
- Sandi terlihat di layar sesi terminalnya.

## Sudah diuji
Rantai Xtigervnc + noVNC + xterm, termasuk ketikan, diuji pada Ubuntu 24.04 x86_64 dengan Chromium.
**Belum diuji** pada Ubuntu 26.04 ARM di bawah PRoot atau di WebView Android.

## Kelayakan
Kesimpulan sementara: layak dicoba tanpa root. Keputusan akhir menunggu uji perangkat di `pengujian.md`.
