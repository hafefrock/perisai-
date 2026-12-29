# Roadmap Pengembangan Perisai (Browser Pribadi Kelas Pro)

Dokumen ini memetakan langkah pengembangan **Perisai** agar semakin maksimal, cepat, privat, dan nyaman untuk kebutuhan pribadi (browsing harian, pengembangan web lokal, dan produksi video).

---

## Status Saat Ini (Sudah Aktif)

- **Browser Inti:** Multi-tab Normal & Incognito, bilah alamat atas/bawah, geser pindah tab, Cari di Halaman, Mode Baca, Mode Gelap Web, Mode Desktop per situs, preset User-Agent, izin situs (kamera/mikrofon/lokasi), Markah, Riwayat, Unduhan, pintasan Layar Utama, Layanan Tetap Aktif (WakeLock), serta tema & warna aksen.
- **Privasi & AdBlock:** Pemblokir iklan & pelacak bawaan, filter kosmetik, aturan blokir/pengecualian kustom, Hanya HTTPS (kecuali host lokal), blokir pop-up, blokir cookie pihak ketiga, sinyal GPC/DNT, kunci screenshot Incognito, dan auto-hapus sesi saat keluar.
- **Mode Developer Lokal:** Buka 1 file HTML lokal, buka seluruh folder proyek web (termasuk hasil build `dist/` / `web-build/` dengan SPA routing), dan akses langsung `localhost` / `127.0.0.1` / `192.168.x.x`.
- **Alat Video Native:**
  - **Rekam Tab** dengan kontrol mengambang terpisah (`PopupWindow`) yang bisa digeser, hitungan mundur 3–2–1, timer, jeda/lanjut, simpan MP4 ke Galeri, dan **tidak ikut terekam**.
  - **Ekspor MP4 Frame-by-Frame** lewat `window.PerisaiVideo` (`MediaCodec` + `MediaMuxer`) + **Panduan Ekspor MP4** bawaan (`Salin Kode` & `Simpan Demo`). Lihat juga `export mp4.md`.

---

## Tahap 1 — Kontrol Halaman & Developer Tools (Prioritas Tinggi)

- [x] **Userscript & Custom CSS Manager**
  - Tambah, edit, hapus, dan aktifkan/nonaktifkan skrip JS/CSS kustom per domain (disimpan di Room).
  - Cocok untuk menggantikan kebutuhan ekstensi sederhana seperti tema gelap khusus, sembunyikan elemen mengganggu, atau tambah tombol pintas pribadi.
  - Import/export daftar userscript ke file `.json`.
- [x] **Mini DevTools Bawaan**
  - Panel bawah untuk melihat `console.log`, `console.warn`, `console.error`, dan error runtime JavaScript dari halaman aktif (sangat membantu saat menguji `index.html` atau folder proyek).
  - Inspeksi permintaan jaringan (*Network log*) sederhana dan evaluasi perintah JS cepat (*JS Console*).
- [x] **Peningkatan Rekam Tab & Ekspor MP4**
  - Opsi pilihan **FPS (15 / 24 / 30 / 60)** dan **kualitas resolusi (720p / 1080p)**.
  - Opsi rekam suara **Mikrofon** saat menggunakan **Rekam Tab**.
  - Dukungan penggabungan **track audio AAC (`.m4a` / `.mp4`)** ke hasil akhir **Ekspor MP4 Frame-by-Frame** (dipotong otomatis sesuai durasi video).

---

## Tahap 2 — Privasi & AdBlock Kelas Pro

- [x] **Integrasi Daftar Filter Komunitas (EasyList / EasyPrivacy)**
  - Unduh & perbarui daftar filter open-source secara berkala ke cache lokal agar pemblokiran iklan/pelacak jauh lebih akurat.
  - Otomatis sembunyikan *cookie consent banner* yang mengganggu.
- [ ] **Kunci Biometrik (`BiometricPrompt`)**
  - Opsi kunci akses untuk membuka tab Incognito, riwayat, atau pengaturan sensitif dengan sidik jari / PIN layar HP.
- [ ] **Backup & Restore Pengaturan**
  - Simpan dan pulihkan markah, aturan filter, userscript, izin situs, serta preferensi tema ke satu file `.json` lokal (tanpa cloud).

---

## Tahap 3 — Media, Unduhan & Manajemen Tab

- [x] **Tab "Rekaman & Ekspor" + Pemutar Video Bawaan (`VideoView` native)**
  - Daftar semua video hasil **Rekam Tab** dan **Ekspor MP4** langsung di dalam Perisai lengkap dengan tombol Putar, Bagikan, dan Hapus.
- [x] **Upgrade Download Manager (`OkHttp`)**
  - Dukungan pause/resume unduhan, tampilan kecepatan & progres detail, serta unduhan file besar yang lebih stabil.
- [x] **Grup Tab & Workspace**
  - Kelompokkan tab berdasarkan konteks (misalnya *Harian*, *Proyek Dev*, *Referensi*) agar puluhan tab tetap rapi.
- [x] **Mode Baca Lebih Cerdas**
  - Adaptasi algoritma mirip *Mozilla Readability* untuk ekstraksi artikel, tabel, dan gambar yang lebih akurat.

---

## Tahap 4 — Eksplorasi Lanjutan (Opsional)

- [x] **Preview Cepat `.jsx` / `.tsx` (Eksperimental)**
  - Mode kompilasi ringan di WebView dengan bantuan CDN (`esm.sh`) khusus untuk skrip React sederhana tanpa terminal.
- [ ] **Modul Rust / WebAssembly**
  - Hanya jika dibutuhkan untuk tugas performa sangat berat (misalnya pencocokan puluhan ribu aturan filter regex secara instan atau pemrosesan media khusus).
- [ ] **Evaluasi Mozilla GeckoView**
  - Pertimbangkan hanya jika suatu saat benar-benar wajib memasang ekstensi browser penuh dari komunitas (seperti *uBlock Origin* atau *Bitwarden*) dan tidak keberatan dengan ukuran APK yang jauh lebih besar.

---

## Prinsip Pengembangan

1. **Tetap ringan & cepat:** Utamakan API native Android & Jetpack Compose sebelum menambah library berat.
2. **Privasi & izin minimal:** Hindari izin penyimpanan luas; gunakan SAF / `MediaStore`.
3. **Aman untuk dev lokal:** Fitur bridge JS (`window.PerisaiVideo`, dll.) wajib tetap dibatasi khusus untuk halaman lokal / `localhost`.
