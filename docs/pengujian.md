# Panduan Pengujian Androlin

Isi kolom hasil dengan **Lolos**, **Gagal**, atau **Lewati**. Untuk kegagalan, catat langkah, pesan galat, dan tangkapan layar.

## Informasi perangkat
- Merek/model:
- Versi Android:
- ABI (lihat menu ⚙): armeabi-v7a, armeabi (32-bit saja)
- Versi Androlin:
- Papan ketik:

Catatan: kunci debug dari GitHub Actions berbeda tiap build. Jika pemasangan ditolak, hapus versi lama dulu; rootfs dan berkas bersama ikut terhapus.

## Tahap 0 — Persiapan
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 0.1 | Actions → `build` pada commit terbaru | Sukses, ada artefak `androlin-debug` | |
| 0.2 | Pasang dan buka APK | Aplikasi terbuka tanpa crash | Lolos |
| 0.3 | Lihat layar utama | Tertulis "Inti Rust" beserta arsitektur | Lolos |
| 0.4 | ⚙ → baris ABI | ABI dan dukungan 32-bit tampil; catat di atas | Lolos (armeabi-v7a, 32-bit ada) |

### Dipindahkan dari roadmap
- [x] Periksa ketersediaan ABI 32-bit pada setiap perangkat Android target dan catat perangkat yang tidak mendukung aplikasi 32-bit.

## Tahap 1 — Antarmuka desktop
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 1.1 | Tekan Aplikasi, cari nama aplikasi | Daftar tersaring | Lolos |
| 1.2 | Ketuk satu aplikasi | Aplikasi terbuka, muncul di "terbaru" | Lolos |
| 1.3 | Tekan lama aplikasi | Tersemat di dock; tekan lama lagi melepasnya | Lolos |
| 1.4 | ⚙ → Pilih wallpaper, lalu Wallpaper bawaan | Latar berganti, lalu kembali | Lolos |
| 1.5 | ⚙ → Jadikan peluncur utama | Tombol Home membuka Androlin | Lolos |
| 1.6 | Putar layar di setiap panel | Tidak crash, tidak tertutup bilah sistem | Lolos (tegak, kiri, kanan; posisi terbalik dari 0.7.3 belum dikonfirmasi) |

### Dipindahkan dari roadmap
- [x] Tangani rotasi layar, berbagai resolusi, dan area aman sistem.

## Tahap 2 — Inti Rust
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 2.1 | Sematkan aplikasi, pilih wallpaper, paksa berhenti, buka lagi | Keduanya tetap ada | Lolos |
| 2.2 | Buka ⚙ | Memori (MB) dan jumlah thread tampil | Lolos |
| 2.3 | Pasang aplikasi Android baru, kembali ke Androlin | Muncul di daftar aplikasi | Lolos |

## Tahap 3 — Runtime Linux
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 3.1 | Buka pertama kali | Ditawari memasang Ubuntu | Lolos (`armhf`) |
| 3.2 | Pasang Ubuntu (Wi-Fi) | Progres unduh, lalu "terpasang" | Lolos (`armhf`) |
| 3.3 | Matikan internet, coba pasang | Pesan "Gagal: …", tidak crash | Lolos (`armhf`) |
| 3.4 | ⚙ → Perintah Ubuntu: `uname -a; head -n 3 /etc/os-release; whoami` | Ubuntu 26.04, `root`, kode 0 | Lolos (`armhf`) |
| 3.5 | `sleep 60`, lalu Hentikan | Perintah berhenti | Lolos (`armhf`) |
| 3.6 | `apt-get update && apt-get install -y nano` | Kode 0 | Lolos (`armhf`) |
| 3.7 | Hapus Ubuntu, lalu pasang lagi | Terhapus, lalu terpasang bersih | Lolos (`armhf`) |
| 3.8 | Ulangi 3.2–3.4 pada perangkat `armhf` | Sama seperti di `arm64` | Lolos (perangkat uji memang `armhf`; `arm64` belum diuji) |

### Dipindahkan dari roadmap
- [ ] Siapkan dua root filesystem Ubuntu 26.04 LTS yang terpisah: ARM64 (`arm64`) dan ARM32 hard-float (`armhf`).
- [ ] Bangun dan validasi rootfs `arm64` secara terpisah.
- [x] Bangun dan validasi rootfs `armhf` secara terpisah.

## Tahap 4 — Terminal
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 4.1 | `>_`, ketuk layar, `ls /`, Enter | Daftar folder tampil | Lolos |
| 4.2 | Ketik lalu Backspace | Tidak ada huruf dobel atau tertinggal | Lolos |
| 4.3 | `sleep 30`, lalu ^C | Kembali ke prompt | Lolos |
| 4.4 | `nano tes.txt`, panah, Ctrl+O, Enter, Ctrl+X | Berkas tersimpan | Lolos |
| 4.5 | `stty size`, putar layar, ulangi | Ukuran berubah mengikuti layar | Lolos |
| 4.6 | `seq 200`, lalu Riwayat ▲ dan ▼ | Baris lama terlihat | Lolos |
| 4.7 | + Baru sampai 4 sesi, coba yang ke-5 | Ada pesan batas sesi | Lolos |
| 4.8 | Ketik `exit` | Muncul "Proses selesai, kode 0" | Lolos |
| 4.9 | Tutup sesi | Sesi hilang dari daftar | Lolos |
| 4.10 | Pindah aplikasi 5 menit, kembali | Sesi masih ada (catat bila mati) | Lolos |

### Dipindahkan dari roadmap
- [x] Implementasikan sesi terminal berbasis PTY menggunakan pustaka yang telah diuji pada Android.

## Tahap 5 — Integrasi Android dan Linux
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 5.1 | Lihat layar utama setelah membuka terminal | Status Ubuntu dan jumlah sesi benar | Lolos |
| 5.2 | ⚙ → Impor berkas, lalu `ls /root/shared` | Berkas terlihat | Lolos |
| 5.3 | `echo halo > /root/shared/a.txt`, Segarkan, Simpan ke… | Isi berkas tersimpan benar | Lolos |
| 5.4 | Bagikan `a.txt` | Aplikasi lain menerima berkas | Lolos |
| 5.5 | `ln -s /etc/hostname /root/shared/tautan`, Segarkan | `tautan` tidak muncul di daftar | Lolos |
| 5.6 | Impor berkas bernama sama dua kali | Salinan kedua diberi awalan angka | Lolos |
| 5.7 | Ubah huruf terminal, buka terminal | Ukuran huruf berubah | Lolos |
| 5.8 | Jalankan `sleep 60` di terminal, buka aplikasi Android, kembali | Sesi masih berjalan | Lolos |

### Dipindahkan dari roadmap
- [x] Uji penggunaan terminal Linux bersamaan dengan proses menjalankan aplikasi Android.

## Tahap 6 — Kinerja dan stabilitas
| No | Yang diukur | Catatan | Hasil |
|---|---|---|---|
| 6.1 | Waktu mulai pertama dan berikutnya | Detik | Menunggu angka |
| 6.2 | Memori saat diam dan saat terminal dipakai | MB | Menunggu angka |
| 6.3 | Baterai setelah 30 menit | Persen | Menunggu angka |
| 6.4 | Memori rendah (buka banyak aplikasi) | Aplikasi pulih tanpa data rusak | Lolos |
| 6.5 | Perangkat dari produsen dan versi Android lain | Daftar perangkat | Lewati (butuh perangkat lain) |

### Dipindahkan dari roadmap
- [ ] Ukur waktu mulai pertama dan waktu mulai berikutnya.
- [ ] Ukur penggunaan memori saat tidak aktif dan saat digunakan.
- [ ] Ukur dampak penggunaan CPU dan baterai.
- [x] Uji kondisi memori rendah dan pemulihan runtime.
- [ ] Uji berbagai versi Android dan perangkat dari beberapa produsen.

### Perbaikan yang perlu dicek
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 6.6 | `stty raw; sleep 20`, lalu tempel teks panjang | Aplikasi tetap responsif; `reset` atau tutup sesi setelahnya | Lolos |
| 6.7 | `yes`, pindah aplikasi 1 menit, kembali, lalu ^C | Tampilan lanjut, proses berhenti | Lolos |
| 6.8 | Kembali ke layar utama berkali-kali | Daftar aplikasi cepat muncul, ikon benar | Lolos |
| 6.9 | Perbarui satu aplikasi Android | Ikon dan nama ikut diperbarui | Lolos |
| 6.10 | `apt-get update` dan `ping`/`curl` setelah pembaruan | DNS tetap berfungsi | Lolos |
| 6.11 | Aktifkan "Jangan simpan aktivitas", pindah aplikasi, kembali | Tidak crash, data tetap ada | Lolos |

## Tahap 7 — GUI Linux
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 7.1 | ⚙ → Desktop Linux → Pasang paket GUI | Terminal menulis "Paket GUI terpasang." | Lolos |
| 7.2 | Mulai GUI | Jendela xterm tampil | Lolos (0.7.4); jendela terlalu kecil, diperbaiki di 0.7.5 |
| 7.3 | Ketik lewat tombol papan ketik noVNC | Huruf muncul benar | Lolos |
| 7.4 | Sentuh, geser, pakai tetikus bila ada | Penunjuk mengikuti | Lolos |
| 7.5 | Putar layar, pindah aplikasi, kembali | Tersambung lagi | Lolos |
| 7.6 | Hentikan GUI, lalu Mulai lagi | Berhasil tanpa galat port | Lolos |
| 7.7 | Pasang paket GUI lagi, lalu Mulai GUI | Jendela xterm memenuhi layar | 0.7.4: kotak kecil; uji di 0.7.5 |
| 7.8 | Tekan Layar penuh, lalu tombol kembali | Bilah tersembunyi lalu muncul lagi, tanpa galat | 0.7.4: layar penuh noVNC galat; uji di 0.7.5 |

### Dipindahkan dari roadmap
- [ ] Evaluasi penanganan papan ketik, penunjuk, sentuhan, dan perubahan ukuran.
- [ ] Nilai batasan kinerja dan kompatibilitas.
- [ ] Dokumentasikan apakah purwarupa layak dijalankan pada Android tanpa root.

## Tahap 8 — Desktop lanjutan
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| 8.1 | Buka terminal, tekan `1/3` di bilah tugas, buka laci aplikasi, lalu tekan sampai kembali ke 1 | Tiap ruang kerja membuka panelnya sendiri | |
| 8.2 | Tutup Androlin dari daftar aplikasi terbaru, buka lagi | Ruang kerja dan panel terakhir kembali | |
| 8.3 | Di terminal jalankan `seq 200`, tekan Simpan | Berkas `sesi-….txt` di folder bersama berisi 1 sampai 200 | |
| 8.4 | ⚙ → Tampilkan proses (saat ada sesi terminal) | Daftar memuat aplikasi dan `bash` | |
| 8.5 | Papan ketik fisik: Ctrl+Alt+1/2/3, T, A, S | Ruang kerja dan panel berganti | Lewati bila tidak ada |
| 8.6 | Tetikus: roda di terminal, klik kanan ikon aplikasi | Riwayat tergulir; aplikasi tersemat | Lewati bila tidak ada |
| 8.7 | Buka dua sesi terminal, tekan `▤`, pilih salah satu, lalu tutup dari `▤` | Sesi yang dipilih terbuka; sesi yang ditutup hilang | |
| 8.8 | Di `▤`, pilih ruang kerja lain; buka dan tutup GUI dari `▤` | Berpindah dengan benar | |
| 8.9 | ⚙ → ganti warna aksen, ukuran ikon, dan aplikasi terbaru; tutup lalu buka Androlin | Berubah dan tetap tersimpan | |
| 8.10 | ⚙ → tambah profil (nama `tes`, perintah `echo halo`), lalu sesi terminal baru | `halo` tampil otomatis | |
| 8.11 | Sematkan beberapa aplikasi | Ikon dock tampil di baris atas bilah tugas | |

## Tampilan baru (0.9.0)
| No | Langkah | Hasil yang diharapkan | Hasil |
|---|---|---|---|
| T.1 | Buka Androlin | Bilah atas, jendela beranda, bilah tugas di tengah bawah | |
| T.2 | Ketuk 1, 2, 3 di bilah atas | Ruang kerja berganti | |
| T.3 | Tombol Mulai, tahan ikon aplikasi | Aplikasi tersemat dan muncul di beranda | |
| T.4 | Di menu Mulai ketik `uname -a`, tekan "Jalankan di terminal" | Sesi baru menjalankan perintah | |
| T.5 | Buka sesi terminal, kembali ke beranda | Jendela `~ : bash` menampilkan baris terakhir | |
| T.6 | Ketuk tiap tombol bilah tugas dan tiap jendela beranda | Panel yang sesuai terbuka | |

Mulai 0.9.0, dock lama diganti: sematan ada di beranda dan menu Mulai, angka ruang kerja di bilah atas, setelan di menu Mulai atau bilah atas.

## Penerimaan MVP
MVP selesai jika semua butir ini terbukti.

- [x] Androlin dapat dipasang dan dijalankan pada perangkat Android tanpa root yang didukung.
- [ ] Pustaka native Android dibangun untuk `arm64-v8a` dan `armeabi-v7a`, disertai deteksi kemampuan runtime/perangkat.
- [ ] Antarmuka desktop tampil dan menangani navigasi dasar.
- [ ] Aplikasi Android yang terpasang dapat dijalankan melalui Android API yang didukung.
- [ ] Kotlin dapat berkomunikasi secara andal dengan inti Rust.
- [ ] Status inti dan pengaturan tersimpan dengan benar.
- [ ] Rootfs Ubuntu 26.04 LTS ARM64 dapat disiapkan dan dijalankan melalui PRoot.
- [x] Rootfs Ubuntu 26.04 LTS ARMHF dapat disiapkan dan dijalankan melalui PRoot pada perangkat yang kompatibel.
- [x] Sesi terminal Bash berfungsi pada daftar perangkat yang didukung.
- [ ] Runtime dapat dihentikan dan dijalankan kembali dengan aman.
- [x] Akses ke file yang dipilih pengguna berfungsi melalui SAF.
- [ ] Pengujian penting untuk siklus hidup, stabilitas, dan keamanan berhasil dilewati.
- [ ] Petunjuk pembangunan dan pemasangan telah didokumentasikan.
