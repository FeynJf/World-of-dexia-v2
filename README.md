# World of Daxia — Aplikasi Android (v3.4)

Game petualangan desa "Village of the Gods". Sejak v3.4 proyek ini adalah **proyek Android native**
(Gradle + Kotlin), bukan lagi proyek web/Capacitor. Tidak perlu Node/npm.

## Struktur
```
app/
  build.gradle.kts            versi, tanda tangan tetap, dependensi
  dexia.keystore              kunci tanda tangan tetap (supaya update bisa menimpa versi lama)
  src/main/
    AndroidManifest.xml
    java/com/feynjf/daxia/
      MainActivity.kt         layar penuh, WebView offline, simpan saat ke background
      GameBridge.kt           jembatan game <-> native (simpan data, update, info perangkat)
      SaveStore.kt            penyimpanan data akun di file (atomik + .bak, ikut Auto Backup)
      UpdateManager.kt        cek rilis GitHub, unduh APK, buka installer
    assets/www/index.html     mesin game (berjalan offline di dalam aplikasi)
    res/                      ikon adaptif, tema, aturan backup
design/                       sumber ikon (make_icon.py) dan CSS tema premium
.github/workflows/            build APK + terbitkan Release otomatis
```

## Build
Push ke `main` → GitHub Actions membuat APK dan menerbitkan **Release** (`WorldOfDaxia-v3.4.0-c<kode>.apk`).
Lokal: `gradle :app:assembleRelease` (butuh Android SDK, JDK 17, Gradle 8.10+).


## Mob & pertarungan (baru di v3.4)
Game sekarang punya **HP** (bar hati di HUD) dan 5 mob liar. Desa adalah **zona aman**: mob tidak masuk dan pemain tidak terluka.

| Mob | Di mana | Perilaku | Drop |
|---|---|---|---|
| Slime | padang, siang | melompat & menyundul | Lendir Slime |
| Babi Hutan | padang, siang | menyeruduk (garis merah = arah) | Taring Babi Hutan |
| Serigala Malam | padang, 19.00-05.00 | menerkam setelah jeda singkat | Bulu Serigala |
| Kelelawar Gua | gua, semua kedalaman | terbang zig-zag, gigit lalu mundur | Sayap Kelelawar |
| Golem Batu | gua, kedalaman 4 m+ | hantaman area (lingkaran merah) | Inti Golem, batu, bijih besi |

- Serang dengan tombol **Aksi** (kapak; damage naik sesuai level kapak, ras Ksatria +). Kritis 12%.
- Skill Ksatria menghantam semua mob di sekitar; Pendukung menyembuhkan 35 HP; dash Pembunuh membuat kebal & melukai mob yang ditembus.
- HP pulih perlahan di luar pertempuran, penuh saat tidur dan naik level, bertambah saat makan. Jika HP habis: pingsan, kehilangan 12% koin, bangun di rumah dengan setengah HP.
- Semua drop bisa dijual ke Pak Bima / Pak Gorin.
- Tuning ada di `MDEF` (statistik) dan `mobCaps()` (jumlah mob) di `app/src/main/assets/www/index.html`.

## Desain (Figma)
UI Kit & Bestiary: https://www.figma.com/design/4cwwoNedIr6tyQtwhNiaFR

## Pembaruan dalam game
Pengaturan → **Cek pembaruan** (dan otomatis saat game dibuka). Game membaca Release terbaru di GitHub,
membandingkan `versionCode` (ada di nama file APK), mengunduh dengan progres, lalu membuka installer Android.
Pertama kali, Android meminta izin "Install aplikasi tidak dikenal" untuk game ini.

## Data akun tidak hilang saat update
Penyebab lama: tiap build CI memakai kunci debug **baru**, sehingga Android menolak menimpa aplikasi dan
pemain harus uninstall (data ikut terhapus). Sekarang:
1. Semua build memakai kunci yang sama (`app/dexia.keystore`) dan `versionCode` selalu naik.
2. Data disimpan ganda: `localStorage` + file native (`files/save`), saling memulihkan.
3. Origin WebView tetap `https://localhost` seperti versi lama.

> **Keamanan:** keystore di repo publik berarti siapa pun bisa menandatangani APK dengan kunci yang sama.
> Untuk rilis serius, buat keystore pribadi, simpan sebagai secret `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
> `KEY_ALIAS`, `KEY_PASSWORD` (workflow otomatis memakainya), lalu hapus `dexia.keystore` dari repo.

> **Satu kali saja:** APK lama (v2.x) ditandatangani kunci acak, jadi pemasangan v3.4 pertama harus
> *uninstall dulu* versi lama. Setelah itu update berikutnya langsung menimpa tanpa kehilangan data.
