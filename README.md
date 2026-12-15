# One UI Volume

Panel volume gaya **One UI 9 (dark)** untuk Android 8.0+ (API 26).

- 1 bar volume + tombol titik tiga -> semua bar (Media, Panggilan, Dering, Notifikasi, Alarm, Sistem)
- Animasi spring saat muncul, saat buka/tutup titik tiga, dan saat bar naik/turun
- Muncul dari tombol volume fisik **atau** geser dari tepi layar (sisi, lebar, tinggi, posisi, jarak bisa diatur)

## Build
Push ke GitHub, workflow `.github/workflows/build.yml` otomatis build.
APK ada di tab **Actions > run terbaru > Artifacts**. Push tag `v1.0` untuk bikin Release.

## Pakai
1. Install APK, buka app.
2. Aktifkan layanan di **Pengaturan > Aksesibilitas > One UI Volume**.
   (Android 13+: kalau diblokir, buka Info Aplikasi > menu titik tiga > *Izinkan pengaturan terbatas*.)
3. Atur pemicu geser di app.
