# World of Daxia - Aplikasi Android native (v3.5)

Game survival-petualangan dengan **dunia tanpa batas**, digambar langsung dengan Canvas Android (Kotlin, tanpa WebView/Node).
Game web lama (Cerita Desa) tetap ada sebagai **Mode Klasik** di layar judul.

## Baru di v3.5
**Fitur survival (terinspirasi game survival-sandbox, dengan desain & nama sendiri)**
- **Kerajinan**: Meja Kerja, Tungku, Obor, Tempat Tidur, Dinding Kayu; alat Kayu → Batu → Besi (+ Pedang Berlian); zirah Kulit & Besi.
- **Tambang bertingkat**: batu bara, besi, emas, berlian di pegunungan. Beliung kayu → batu & batu bara; beliung batu → besi; beliung besi → emas & berlian.
- **Lapar & makanan**: bar lapar, beri, daging mentah, daging panggang (tungku), roti. Kelaparan menguras HP (tidak sampai mati).
- **Pertanian**: benih dari rumput liar → tanam di rumput → tumbuh 3 tahap → panen gandum + benih → roti.
- **Tempat tidur**: tidur malam hari melompat ke pagi, HP pulih, titik kembali tersimpan. Siang hari = bongkar.
- **Obor** menerangi malam dan **menahan spawn mob musuh** dalam radius 9 petak.
- Menu **Tas & Kerajinan** (daftar resep dengan status bahan/stasiun, detail, tombol Buat).
- Menu **Online Status (Coming Soon)**: status server, fitur akan datang (Co-op, Teman & Party, Papan Peringkat), tombol "Ingatkan saya".

**8 mob baru** (total 12): Sapi, Babi, Domba, Ayam (pasif, kabur saat dipukul) · Zombi (terbakar di siang hari) · Kerangka Pemanah (menembak panah, terhalang dinding) ·
Laba-laba Gua (netral siang, agresif malam, menerkam) · Peledak Lumut (sumbu 1,4 dtk lalu meledak; merusak tanaman/obor; batal jika kamu kabur).
Aturan respawn tetap: mob mati tidak langsung muncul lagi di dekat pemain (25 dtk global, 30 petak/180 dtk di titik kematian, spawn di luar layar).

**Desain "Neon Gamer"**: panel potong-sudut bertepi neon cyan→magenta, tombol bercahaya, slot berbingkai kelangkaan, bar bersegmen, ikon item baru,
transisi terrain halus (tepi rumput/pasir/hutan), cahaya obor & Kristal di malam hari. UI Kit lengkap ada di Figma:
https://www.figma.com/design/4cwwoNedIr6tyQtwhNiaFR (halaman "v3.5 Neon Gamer").

**Optimasi performa**
- Terrain digambar dari array chunk (satu salinan per frame) alih-alih ribuan pencarian HashMap; perubahan pemain diterapkan langsung ke chunk.
- Thread latar membuat chunk di sekitar pemain sebelum dibutuhkan (tidak tersendat saat berjalan jauh).
- Panel/tombol/slot UI digambar sekali ke bitmap lalu dipakai ulang (tanpa membuat shader tiap frame); cahaya memakai bitmap, bukan gradien per frame.
- **Efek visual adaptif**: bila frame lambat, efek berat (transisi tepi, riak air, cahaya malam, bayangan) dimatikan bertahap; bila lancar lama, dinyalakan lagi.
- Pengaturan baru: Kualitas grafis (Otomatis/Tinggi/Hemat = resolusi 67%), Efek visual (Otomatis/Tinggi/Sedang/Rendah), Batas FPS (Otomatis/30/60).
  Menu & judul otomatis dibatasi 30 FPS; HP RAM kecil memulai di 30 FPS & efek sedang.

## Struktur
```
app/src/main/java/com/feynjf/daxia/
  MainActivity.kt      host native      ClassicActivity.kt  Mode Klasik (WebView)
  game/   logika murni Kotlin (diuji di JVM): Noise, World, Items (item & resep), Game (pemain, mob, spawner, kerajinan, tani), SaveCodec
  ui/     GameView (loop, sentuhan, semua layar), Art (gambar tile/benda/karakter/mob), Ui (panel/tombol neon + cache bitmap), Sfx
  UpdateManager.kt  SaveStore.kt  GameBridge.kt
app/src/main/assets/www/   game web lama (Mode Klasik)
tools/   tes JVM (run-tests.sh) dan harness render layar ke PNG
```

## Kontrol
Geser di kiri = jalan. Tombol aksi (tahan) = tebas / tebang / tambang sesuai slot terpilih; slot lain: pasang benda / makan.
Ketuk slot hotbar untuk memilih (ketuk lagi = pakai). Ikon tas = Tas & Kerajinan. Ikon peta atau minimap = peta.

## Build
Push ke `main` → GitHub Actions membangun APK dan menerbitkan **Release** `WorldOfDaxia-v3.5.0-c<kode>.apk` (versionCode = 3500 + nomor run).
Lokal: `gradle :app:assembleRelease` (Android SDK, JDK 17, Gradle 8.10+).

## Pengujian
- `tools/run-tests.sh <kotlinc>`: 94 pemeriksaan logika (dunia, pertarungan, kerajinan, tier tambang, tani, tidur, lapar, 12 mob, spawner & aturan respawn, peta, simpan/muat termasuk format lama).
- Seluruh kode dikompilasi terhadap android.jar (API 34) dan layar dirender lewat `tools/render-harness`.
- **Belum diuji di perangkat/emulator sungguhan** (kecepatan frame, sentuhan, suara, memori): ukur di HP setelah build pertama.

## Pembaruan dalam game & data akun
Judul/Pengaturan → **Perbarui** (membaca GitHub Releases, unduh dengan progres, buka installer). Kunci tanda tangan tetap (`app/dexia.keystore`) dan versionCode selalu naik,
sehingga update menimpa versi lama tanpa menghapus data. Data dunia di `files/save` (atomik + .bak) dan ikut Auto Backup. Data v3.4 tetap bisa dimuat.

> **Keamanan:** keystore di repo publik berarti siapa pun bisa menandatangani APK dengan kunci yang sama. Untuk rilis serius buat keystore pribadi dan simpan sebagai secret
> `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, lalu hapus `dexia.keystore`.

## Belum dipindah ke native (masih di Mode Klasik)
Desa berisi NPC & dialog, toko, misi/tutorial, gua tambang berdimensi sendiri, ras/skill. Rencana: pindahkan satu per satu ke dunia tanpa batas.
