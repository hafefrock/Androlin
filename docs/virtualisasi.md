# Riset virtualisasi (Tahap 8)

## Android Virtualization Framework (AVF)
- Hanya perangkat ARM64 ([ikhtisar AVF](https://source.android.com/docs/core/virtualization)).
- API Java-nya `@SystemApi` dan butuh izin terbatas `MANAGE_VIRTUAL_MACHINE`, sehingga aplikasi pihak ketiga tidak bisa memakainya secara normal. Untuk pengembangan, izin bisa diberikan lewat `adb shell pm grant`. API muncul di Android 14 ([README AVF](https://android.googlesource.com/platform/packages/modules/Virtualization/%2B/HEAD/libs/framework-virtualization/README.md), dibaca 2 Januari 2027).

## Keputusan
Tidak dipakai. Androlin menargetkan aplikasi biasa tanpa root, dan perangkat uji yang ada hanya 32-bit. PRoot tetap satu-satunya runtime.

Emulasi penuh (misalnya QEMU tanpa akselerasi) tidak diteliti di sini; perkiraan awal, terlalu lambat untuk ponsel.
