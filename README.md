# SwayWall

Aplikasi live wallpaper Android ringan with 5 languages (Indonesian, English, Japanese, Russian, Spanish), ditulis native Java
tanpa AndroidX. Ukuran APK sekitar 45 KB dan tidak meminta izin internet
maupun galeri; foto dipilih lewat pemilih foto sistem.

## Fitur

- **Bentuk** — foto tampil di dalam 6 pilihan bentuk di atas latar warna
  senada, lalu mengembang memenuhi layar saat kunci dibuka.
- **Ayun** — tandai area foto dengan kuas, penghapus, atau tongkat;
  area itu meregang dan bergoyang mengikuti kemiringan ponsel.
- Editor model ibisPaint: halaman terkunci, baris alat bisa digeser,
  undo, alat geser layar, zoom cubit, dan warna penanda bisa diganti.
- Berhenti saat layar mati atau mode hemat daya aktif.

## Syarat

- Android 8.0 (API 26) ke atas.
- Mode Ayun dipasang sebagai wallpaper **Layar kunci**; mode Bentuk sebagai
  **Layar utama dan layar kunci**.

## Membangun dari sumber

Butuh JDK 17 dan Android SDK platform 34 + build-tools 34.0.0.
Sesuaikan path di `build.sh`, lalu jalankan:

```bash
./build.sh
```

APK hasil build ada di folder di atas folder proyek. Kunci penandatanganan
debug dibuat otomatis saat build pertama dan tidak ikut di repo ini.

## Catatan

Implementasi orisinal yang terinspirasi konsep live wallpaper bentuk dan
ayunan. Tidak berafiliasi dengan DropWall, Google Pixel, maupun OriginOS,
dan tidak memuat kode atau aset dari aplikasi lain.
