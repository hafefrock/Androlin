# Androlin — Peta Jalan Pengembangan

> Lingkungan desktop Android dengan Linux sebagai fokus utama  
> Target: berbagai perangkat Android · Tanpa root · ARM64 + ARM32  
> Teknologi utama: Rust + Kotlin · Jetpack Compose · Ubuntu 26.04 LTS (ARM64 + ARMHF) · PRoot

## 1. Visi Proyek

Androlin adalah lingkungan desktop yang berfokus pada Linux dan berjalan sebagai aplikasi/peluncur Android. Androlin menggabungkan akses ke aplikasi Android dengan lingkungan pengguna Linux dalam satu antarmuka bergaya desktop.

Androlin dirancang berdasarkan prinsip-prinsip berikut:

- **Mengutamakan tanpa root:** versi awal harus dapat berjalan tanpa akses root.
- **Lintas perangkat:** mendukung berbagai perangkat Android dengan mempertimbangkan versi Android, ABI, kapasitas memori, dan batasan dari produsen perangkat.
- **Berfokus pada Linux:** lingkungan pengguna Linux dan kemampuan terminal merupakan fitur inti, bukan fitur tambahan.
- **Inti Rust:** gunakan Rust untuk mengatur runtime, mengelola status desktop, mengawasi proses, dan menyediakan layanan bersama.
- **Integrasi Kotlin:** gunakan Kotlin untuk Android API, siklus hidup aplikasi, antarmuka, izin, intent, dan integrasi platform.
- **Arsitektur modular:** pisahkan antarmuka Android, inti Rust, dan runtime Linux agar masing-masing dapat dikembangkan dan dirawat secara mandiri.
- **Keamanan dan keandalan:** patuhi batasan kotak isolasi aplikasi dan siklus hidup Android.

## 2. Cakupan Produk

### Versi MVP Awal

Rilis pertama yang dapat digunakan harus mencakup:

1. Antarmuka peluncur bergaya desktop.
2. Dock, bilah tugas, laci aplikasi, dan ruang kerja dasar.
3. Inti Rust yang terhubung dengan aplikasi Android.
4. Lingkungan pengguna Ubuntu 26.04 LTS untuk ARM64 dan ARMHF. Masing-masing dikelola melalui PRoot dengan rootfs tersendiri.
5. Terminal dengan sesi Bash.
6. Menjalankan aplikasi Android melalui Android API yang didukung.
7. Akses file dasar melalui Storage Access Framework (SAF) Android.
8. Status runtime dan pengaturan dasar.

### Belum Termasuk dalam MVP

- Menggantikan Android atau kernelnya.
- Modifikasi sistem yang hanya dapat dilakukan dengan akses root.
- Mengambil alih pengelola jendela seluruh sistem Android.
- Menjalankan aplikasi GUI Linux secara langsung di desktop Android.
- Mengandalkan Android Virtualization Framework (AVF) sebagai fitur umum untuk aplikasi pihak ketiga.
- Emulasi x86_64 sebagai target runtime bawaan.

Hal-hal tersebut dapat diteliti pada tahap berikutnya jika perangkat dan platform mendukungnya.

## 3. Tumpukan Teknologi

| Area | Teknologi | Tanggung Jawab |
|---|---|---|
| Aplikasi Android | Kotlin | Siklus hidup Android dan API platform |
| Antarmuka desktop | Jetpack Compose | Peluncur dan antarmuka desktop |
| Inti native | Rust | Status, pengaturan runtime, dan layanan |
| Penghubung Android | JNI | Komunikasi antara Kotlin dan Rust |
| Lingkungan pengguna Linux | Ubuntu 26.04 LTS ARM64 + ARMHF | Rootfs terpisah untuk setiap arsitektur |
| Runtime | PRoot | Menjalankan lingkungan pengguna tanpa root |
| Basis data lokal | SQLite | Menyimpan metadata dan pengaturan |
| Sistem pembangunan | Gradle + Cargo + Android NDK (GitHub Actions) | Membangun aplikasi Android dan Rust |
| Protokol bersama | JSON/Serde atau pesan IPC yang ditentukan | Komunikasi terstruktur |

Gunakan JNI untuk operasi kendali yang tidak terlalu sering. Hindari pemanggilan JNI berulang dalam jumlah besar. Gunakan mekanisme IPC yang sesuai untuk komunikasi dengan proses di dalam runtime Linux.

### Target Ubuntu dan Arsitektur Prosesor

Androlin menggunakan **Ubuntu 26.04 LTS (Resolute Raccoon)** sebagai satu-satunya distribusi Linux yang direncanakan untuk lini produk awal. Ubuntu 26.04 LTS mendukung `arm64` dan `armhf`. Pemeliharaan keamanan standar dijadwalkan hingga Mei 2031. Lihat [catatan rilis Ubuntu 26.04](https://documentation.ubuntu.com/release-notes/26.04/) dan [siklus rilis Ubuntu](https://ubuntu.com/about/release-cycle).

| Target Androlin | ABI Android | Arsitektur lingkungan pengguna Ubuntu | Rootfs |
|---|---|---|---|
| ARM 64-bit | `arm64-v8a` | `arm64` / AArch64 | `linux/ubuntu/26.04/arm64/` |
| ARM 32-bit | `armeabi-v7a` | `armhf` / ARM hard-float | `linux/ubuntu/26.04/armhf/` |

**Perbedaan arsitektur yang penting:** nama ABI Android dan nama arsitektur paket Ubuntu saling berkaitan, tetapi tidak dapat dipertukarkan. `armeabi-v7a` adalah ABI untuk pustaka native Android, sedangkan target lingkungan pengguna ARM 32-bit Ubuntu yang sesuai adalah `armhf`. Simpan image rootfs, metadata paket, konfigurasi bootstrap, dan pengujian runtime secara terpisah untuk setiap arsitektur.

Perangkat dapat memiliki prosesor 64-bit tetapi tidak mendukung aplikasi Android 32-bit. Androlin harus mendeteksi ABI Android yang benar-benar didukung perangkat sebelum memuat pustaka native. Secara terpisah, Androlin juga harus menguji apakah kernel perangkat mendukung eksekusi program Linux ARMHF. Dukungan APK `armeabi-v7a` pada Android tidak otomatis membuktikan bahwa rootfs ARMHF melalui PRoot dapat berjalan.

Kedua varian rootfs merupakan lingkungan yang berdiri sendiri. Jangan mencampur berkas biner, pustaka, atau basis data paket antara `arm64` dan `armhf`. PRoot menjalankan lingkungan pengguna; PRoot tidak menyediakan kernel Linux terpisah.

## 4. Struktur Repositori

```text
Androlin/
├── android/
│   ├── app/
│   ├── launcher/
│   ├── desktop-ui/
│   ├── terminal-ui/
│   ├── system-integration/
│   ├── storage/
│   └── settings/
│
├── rust/
│   ├── Cargo.toml
│   ├── desktop-core/
│   ├── runtime-manager/
│   ├── process-manager/
│   ├── terminal-core/
│   ├── resource-monitor/
│   ├── storage-engine/
│   ├── ipc-protocol/
│   └── android-bridge/
│
├── linux/
│   ├── ubuntu/
│   │   └── 26.04/
│   │       ├── arm64/
│   │       │   ├── rootfs/
│   │       │   ├── bootstrap/
│   │       │   └── packages/
│   │       └── armhf/
│   │           ├── rootfs/
│   │           ├── bootstrap/
│   │           └── packages/
│   ├── runtime/
│   │   ├── proot/
│   │   └── rootfs-manager/
│   └── scripts/
│
├── shared/
│   ├── protocols/
│   └── schemas/
│
├── docs/
│   ├── architecture.md
│   ├── security.md
│   ├── performance.md
│   └── roadmap.md
│
├── README.md
└── LICENSE
```

## 5. Tahapan Pengembangan

### Tahap 0 — Persiapan Proyek dan Validasi Teknis

- [x] Buat repositori Androlin dan dokumentasi dasar.
- [x] Tentukan versi minimum Android yang akan didukung. (Android 8.0 / API 26)
- [x] Siapkan Gradle, Kotlin, dan Jetpack Compose; APK dibangun lewat GitHub Actions (tanpa Android Studio).
- [x] Siapkan toolchain Rust dan target Android NDK.
- [x] Atur filter ABI native Android untuk `arm64-v8a` dan `armeabi-v7a`.
- [x] Atur target Rust untuk Android: `aarch64-linux-android` dan `armv7-linux-androideabi`.
- [ ] Periksa ketersediaan ABI 32-bit pada setiap perangkat Android target dan catat perangkat yang tidak mendukung aplikasi 32-bit.
- [x] Bangun dan jalankan aplikasi Android sederhana.
- [x] Bangun pustaka Rust sederhana untuk Android.
- [x] Uji pemanggilan JNI dari Kotlin ke Rust pada perangkat fisik.
- [ ] Catat petunjuk pembangunan dan batasan perangkat yang sudah diketahui.

**Target hasil:** lingkungan pengembangan Android dan Rust yang dapat disiapkan ulang secara konsisten.

**Status:** sebagian. APK dibangun lewat GitHub Actions dan JNI berjalan di perangkat fisik; pemeriksaan ABI 32-bit dan catatan batasan perangkat belum selesai.

### Tahap 1 — Antarmuka Desktop

- [x] Buat titik masuk peluncur dan layar desktop.
- [x] Buat tata letak ruang kerja desktop.
- [x] Buat fitur pemilihan wallpaper.
- [x] Buat dock dan bilah tugas.
- [x] Buat laci aplikasi.
- [x] Jalankan aplikasi Android yang terpasang melalui intent dan API paket Android.
- [x] Tambahkan layar pengaturan dasar.
- [x] Simpan preferensi antarmuka pengguna.
- [ ] Tangani rotasi layar, berbagai resolusi, dan area aman sistem.

**Target hasil:** peluncur Android bergaya desktop yang berfungsi.

**Status:** kode selesai dan build berhasil; belum divalidasi di perangkat fisik.

### Tahap 2 — Integrasi Inti Rust

- [x] Buat workspace Rust dan crate inti.
- [x] Implementasikan model status `desktop-core`.
- [x] Implementasikan penghubung JNI Kotlin/Rust.
- [x] Tentukan tipe permintaan dan respons yang konsisten.
- [x] Tambahkan pencatatan log terstruktur dan penanganan kesalahan.
- [x] Integrasikan SQLite melalui `storage-engine`.
- [x] Implementasikan pemantauan sumber daya dasar.
- [x] Tambahkan proses inisialisasi dan penghentian yang aman terhadap siklus hidup aplikasi.

**Target hasil:** antarmuka desktop menggunakan layanan inti yang ditangani Rust.

**Status:** kode selesai, tes Rust dan build berhasil; belum divalidasi di perangkat fisik.

### Tahap 3 — Fondasi Runtime Linux

- [x] Tentukan strategi pemasangan dan pembaruan rootfs.
- [ ] Siapkan dua root filesystem Ubuntu 26.04 LTS yang terpisah: ARM64 (`arm64`) dan ARM32 hard-float (`armhf`).
- [x] Verifikasi berkas hasil unduhan dan sumber paket (SHA-256 dari server resmi lewat HTTPS; tanda tangan GPG belum diperiksa).
- [ ] Bangun dan validasi rootfs `arm64` secara terpisah.
- [ ] Bangun dan validasi rootfs `armhf` secara terpisah.
- [x] Uji apakah kernel perangkat dapat menjalankan lingkungan pengguna Linux ARM64 atau ARMHF yang dipilih. Jangan menyimpulkannya hanya dari ABI APK Android.
- [x] Pisahkan indeks paket, pustaka, dan konfigurasi runtime berdasarkan arsitektur.
- [x] Simpan rootfs di penyimpanan privat aplikasi.
- [x] Implementasikan proses penyiapan awal saat aplikasi pertama kali dijalankan.
- [x] Integrasikan PRoot dan validasi kompatibilitas Android yang diperlukan.
- [x] Implementasikan fungsi untuk memulai, menghentikan, dan memeriksa status runtime.
- [x] Jalankan proses shell dasar.
- [x] Tangani log runtime dan kegagalan saat memulai.
- [x] Dokumentasikan kebutuhan penyimpanan, izin, dan sumber daya.

**Target hasil:** lingkungan pengguna Ubuntu 26.04 LTS ARM64 dan ARMHF masing-masing dapat dijalankan tanpa root pada perangkat uji yang kompatibel.

**Status:** berlangsung. Rootfs, PRoot, dan perintah Bash sekali jalan terbukti berjalan di satu perangkat fisik (31 Desember 2026). Penyiapan awal, pasang ulang, dan `docs/runtime.md` sudah dibuat (`apt-get` sudah berhasil di perangkat). Validasi terpisah `arm64` dan `armhf` belum selesai.

### Tahap 4 — Pengelolaan Terminal dan Proses

- [x] Buat layar terminal dan antarmuka sesi.
- [ ] Implementasikan sesi terminal berbasis PTY menggunakan pustaka yang telah diuji pada Android.
- [x] Dukung sesi Bash interaktif.
- [x] Tangani perubahan ukuran terminal dan masukan pengguna dengan benar.
- [x] Implementasikan pembuatan dan penghentian sesi.
- [x] Pantau proses yang dijalankan oleh runtime Linux Androlin.
- [x] Implementasikan pengelolaan siklus hidup perintah dan sesi secara aman.
- [ ] Simpan keluaran terminal dan metadata sesi jika diperlukan.

**Target hasil:** terminal Linux yang dapat digunakan dan terintegrasi dengan Androlin.

**Status:** kode selesai, tes PTY di host dan build berhasil; belum diuji di perangkat. Belum ada warna, salin teks, atau layanan latar depan.

### Tahap 5 — Integrasi Android dan Linux

- [x] Tambahkan katalog aplikasi Android dan tindakan untuk menjalankannya.
- [x] Tampilkan status runtime Linux pada antarmuka desktop.
- [x] Implementasikan pemilihan dan berbagi file melalui SAF.
- [x] Tentukan pemetaan penyimpanan bersama yang terkontrol untuk PRoot.
- [x] Tambahkan pengaturan runtime dan terminal.
- [x] Tambahkan pesan kesalahan yang jelas untuk operasi yang tidak didukung.
- [ ] Uji penggunaan terminal Linux bersamaan dengan proses menjalankan aplikasi Android.

**Target hasil:** pengalaman Android dan Linux yang terpadu tanpa melanggar batasan normal aplikasi Android.

**Status:** kode selesai dan build berhasil; belum diuji di perangkat. Panduan uji: `docs/pengujian.md`.

### Tahap 6 — Kinerja, Kompatibilitas, dan Stabilitas

- [ ] Ukur waktu mulai pertama dan waktu mulai berikutnya.
- [ ] Ukur penggunaan memori saat tidak aktif dan saat digunakan.
- [ ] Ukur dampak penggunaan CPU dan baterai.
- [ ] Implementasikan pemuatan runtime hanya saat diperlukan.
- [ ] Hindari pekerjaan latar belakang yang tidak diperlukan.
- [ ] Tangani pembuatan ulang proses Android dan perubahan siklus hidup aktivitas.
- [ ] Uji kondisi memori rendah dan pemulihan runtime.
- [ ] Uji berbagai versi Android dan perangkat dari beberapa produsen.
- [ ] Dokumentasikan perangkat yang tidak didukung dan batasan yang diketahui.
- [ ] Perbaiki masalah stabilitas dan keamanan dengan prioritas tinggi.

**Target hasil:** kandidat rilis MVP yang stabil pada daftar perangkat yang didukung.

### Tahap 7 — Riset dan Purwarupa GUI Linux

Tahap ini bersifat eksperimental dan tidak boleh menghambat penyelesaian MVP yang berfokus pada terminal.

- [ ] Teliti pendekatan tampilan Linux yang kompatibel dengan Android.
- [ ] Tentukan arsitektur penghubung tampilan dan masukan pengguna.
- [ ] Evaluasi pilihan berbasis Wayland dan kebutuhan integrasinya dengan Android.
- [ ] Buat purwarupa untuk menampilkan satu aplikasi GUI Linux.
- [ ] Evaluasi penanganan papan ketik, penunjuk, sentuhan, dan perubahan ukuran.
- [ ] Nilai batasan kinerja dan kompatibilitas.
- [ ] Dokumentasikan apakah purwarupa layak dijalankan pada Android tanpa root.

**Target hasil:** bukti konsep GUI Linux yang terdokumentasi, jika secara teknis memungkinkan.

### Tahap 8 — Fitur Desktop Lanjutan

- [ ] Tambahkan beberapa ruang kerja.
- [ ] Tingkatkan pengelolaan jendela dan tugas di dalam Androlin.
- [ ] Tambahkan opsi kustomisasi desktop.
- [ ] Tambahkan profil runtime.
- [ ] Tambahkan tampilan lanjutan untuk sumber daya dan proses.
- [ ] Tingkatkan dukungan papan ketik dan tetikus.
- [ ] Teliti virtualisasi opsional hanya jika akses platform dan dukungan perangkat memungkinkan.

**Target hasil:** lingkungan desktop Androlin dengan fitur yang lebih lengkap.

### Referensi Konfigurasi ABI Android

Aplikasi Android sebaiknya menyertakan kedua ABI native jika sistem pembangunan dan perangkat mendukungnya:

```kotlin
android {
    defaultConfig {
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }
}
```

Target Rust untuk penghubung native Android:

```text
aarch64-linux-android
armv7-linux-androideabi
```

Target Rust tersebut digunakan untuk membangun pustaka native Android. Target ini berbeda dari arsitektur rootfs Ubuntu (`arm64` dan `armhf`).

## 6. Tanggung Jawab Modul Rust

| Modul | Tanggung Jawab |
|---|---|
| `desktop-core` | Status ruang kerja dan logika utama desktop |
| `runtime-manager` | Siklus hidup dan konfigurasi runtime Linux |
| `process-manager` | Pengawasan proses yang dimiliki runtime Androlin |
| `terminal-core` | Sesi terminal, integrasi PTY, dan masukan/keluaran |
| `resource-monitor` | Pengukuran penggunaan sumber daya Androlin/runtime |
| `storage-engine` | Penyimpanan permanen SQLite dan metadata |
| `ipc-protocol` | Pesan bertipe dan definisi protokol |
| `android-bridge` | Penghubung JNI antara Kotlin dan Rust |

## 7. Tanggung Jawab Modul Kotlin

| Paket/modul | Tanggung Jawab |
|---|---|
| `app` | Titik masuk aplikasi dan penyiapan dependensi |
| `launcher` | Integrasi peluncur dan proses menjalankan aplikasi Android |
| `desktop-ui` | Desktop, dock, bilah tugas, dan laci aplikasi |
| `terminal-ui` | Tampilan terminal dan masukan pengguna |
| `system-integration` | Intent, siklus hidup, izin, dan Android API |
| `storage` | Alur SAF dan akses file dari sisi Android |
| `settings` | Preferensi pengguna dan antarmuka konfigurasi |

## 8. Keamanan dan Batasan Platform

- MVP Androlin tidak boleh membutuhkan akses root.
- Androlin adalah aplikasi/peluncur Android, bukan pengganti sistem operasi Android.
- Aplikasi Android tetap tunduk pada kotak isolasi aplikasi dan aturan normal untuk menjalankan aktivitas.
- Androlin boleh mengawasi proses milik runtime Linux-nya sendiri, tetapi tidak boleh mencoba mengendalikan proses privat milik aplikasi lain.
- Simpan rootfs Linux di penyimpanan privat aplikasi secara bawaan.
- Gunakan SAF untuk file bersama yang dipilih pengguna; jangan menganggap aplikasi memiliki akses bebas ke seluruh sistem berkas.
- Validasi argumen runtime dan hindari meneruskan masukan yang tidak tepercaya ke perintah shell.
- Verifikasi unduhan rootfs dan paket melalui sumber tepercaya serta pemeriksaan integritas.
- Perlakukan PRoot sebagai mekanisme kompatibilitas lingkungan pengguna, bukan kernel Linux terpisah atau mesin virtual penuh.
- Dukungan GUI Linux membutuhkan lapisan integrasi tampilan dan masukan; fitur ini tidak tersedia secara otomatis melalui PRoot.
- Batasan siklus hidup Android dan eksekusi latar belakang harus dipatuhi.
- AVF tidak boleh dianggap sebagai dependensi aplikasi pihak ketiga yang tersedia secara universal.

## 9. Kriteria Penerimaan MVP

MVP dianggap selesai jika seluruh kriteria berikut terpenuhi:

- [x] Androlin dapat dipasang dan dijalankan pada perangkat Android tanpa root yang didukung.
- [ ] Pustaka native Android dibangun untuk `arm64-v8a` dan `armeabi-v7a`, disertai deteksi kemampuan runtime/perangkat.
- [ ] Antarmuka desktop tampil dan menangani navigasi dasar.
- [ ] Aplikasi Android yang terpasang dapat dijalankan melalui Android API yang didukung.
- [ ] Kotlin dapat berkomunikasi secara andal dengan inti Rust.
- [ ] Status inti dan pengaturan tersimpan dengan benar.
- [ ] Rootfs Ubuntu 26.04 LTS ARM64 dapat disiapkan dan dijalankan melalui PRoot.
- [ ] Rootfs Ubuntu 26.04 LTS ARMHF dapat disiapkan dan dijalankan melalui PRoot pada perangkat yang kompatibel.
- [ ] Sesi terminal Bash berfungsi pada daftar perangkat yang didukung.
- [ ] Runtime dapat dihentikan dan dijalankan kembali dengan aman.
- [ ] Akses ke file yang dipilih pengguna berfungsi melalui SAF.
- [ ] Pengujian penting untuk siklus hidup, stabilitas, dan keamanan berhasil dilewati.
- [ ] Petunjuk pembangunan dan pemasangan telah didokumentasikan.

## 10. Strategi Rilis

| Rilis | Cakupan |
|---|---|
| `0.1.0` | Kerangka proyek dan purwarupa antarmuka desktop |
| `0.2.0` | Inti Rust dan integrasi JNI |
| `0.3.0` | Purwarupa runtime Ubuntu 26.04 LTS ARM64 + PRoot |
| `0.3.1` | Rootfs Ubuntu 26.04 LTS ARMHF dan dukungan runtime 32-bit |
| `0.4.0` | Pengelolaan terminal, proses, dan sesi |
| `0.5.0` | Integrasi Android/Linux |
| `0.9.0` | Kandidat rilis MVP dan pengujian kompatibilitas |
| `1.0.0` | MVP stabil |
| `1.x` | Hasil riset GUI dan fitur desktop lanjutan |

Nomor versi merupakan target perencanaan dan dapat berubah setelah proses implementasi serta pengujian menemukan batasan teknis.

## 11. Status Proyek Saat Ini

**Nama proyek:** Androlin  
**Tahap:** Tahap 4–5 diimplementasikan, menunggu uji perangkat (31 Desember 2026)  
**Arsitektur:** Aplikasi/peluncur Android yang berfokus pada Linux  
**Model hak akses:** Tanpa root  
**Distribusi Linux:** Ubuntu 26.04 LTS (Resolute Raccoon)  
**ABI native Android:** `arm64-v8a` dan `armeabi-v7a`  
**Arsitektur rootfs Ubuntu:** `arm64` dan `armhf`, dikelola secara terpisah  
**Runtime:** PRoot  
**Prioritas berikutnya:** jalankan `docs/pengujian.md` Tahap 0–5, lalu Tahap 6  
**Fokus MVP:** Antarmuka Desktop + Inti Rust + Runtime Ubuntu 26.04 LTS + Terminal

---

**Aturan pengembangan:** selesaikan dan validasi setiap tahap sebelum menjadikan tahap berikutnya sebagai dependensi. Riset GUI Linux dan virtualisasi tidak boleh menjadi penghambat jalur utama pengembangan MVP pertama.
