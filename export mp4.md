# Panduan Ekspor Video Frame-by-Frame ke MP4 (Perisai)

Perisai menyediakan jembatan JavaScript native **`window.PerisaiVideo`** yang memakai **hardware encoder Android (`MediaCodec` + `MediaMuxer`)** untuk merakit frame `<canvas>` menjadi video **`.mp4` H.264** langsung ke Galeri (`Movies/Perisai`).

> **Catatan keamanan:** Bridge ini hanya aktif di **file HTML lokal**, **folder proyek lokal** (`http://perisai.localhost/`), dan **server lokal** (`localhost`, `127.0.0.1`, `10.0.2.2`, `192.168.x.x`). Di situs internet biasa, semua pemanggilan otomatis ditolak.

---

## 1. Daftar Perintah `window.PerisaiVideo`

| Metode | Fungsi |
| --- | --- |
| `isAvailable()` | Mengembalikan `true` jika halaman dibuka di Perisai pada origin lokal. |
| `begin(width, height, fps)` | Memulai sesi ekspor MP4 baru. Resolusi otomatis dibulatkan ke kelipatan 16 (min 160, maks 1920). |
| `begin(width, height, fps, fileName)` | Sama seperti di atas, dengan nama file khusus (contoh: `"animasi.mp4"`). |
| `addFrame(dataUrlOrBase64)` | Menambahkan 1 frame gambar (PNG/JPEG/WebP data URL atau Base64 murni). |
| `finish()` | Mengakhiri ekspor dan menyimpan file `.mp4` ke Galeri (`Movies/Perisai`). |
| `cancel()` | Membatalkan ekspor yang sedang berjalan dan menghapus file sementara. |
| `getFrameCount()` | Mengembalikan jumlah frame yang sudah diterima. |

---

## 2. Event Selesai / Gagal (Opsional)

Untuk memantau status akhir ekspor langsung dari JavaScript:

```js
window.addEventListener("perisai:video-done", (e) => {
  // e.detail = { ok: boolean, fileName: string, frames: number, error?: string }
  if (e.detail.ok) {
    console.log("Berhasil:", e.detail.fileName, e.detail.frames, "frame");
  } else {
    console.log("Gagal / dibatalkan:", e.detail.error);
  }
});
```

---

## 3. Potongan Kode untuk Proyek yang Sudah Ada

Tempel fungsi ini lalu panggil dari tombol **Export** di proyekmu:

```js
async function exportVideo(canvas, totalFrames, fps = 30) {
  if (!window.PerisaiVideo || !window.PerisaiVideo.isAvailable()) {
    alert("Buka file lokal / localhost di Perisai.");
    return;
  }

  const ok = window.PerisaiVideo.begin(
    canvas.width,
    canvas.height,
    fps,
    "hasil_video.mp4"
  );
  if (!ok) return;

  for (let i = 0; i < totalFrames; i++) {
    drawFrame(i); // ganti dengan fungsi gambar animasimu di canvas
    window.PerisaiVideo.addFrame(canvas.toDataURL("image/jpeg", 0.92));
    await new Promise((r) => setTimeout(r, 0)); // jaga UI & pil progres tetap halus
  }

  window.PerisaiVideo.finish();
}
```

---

## 4. Cara Menjalankan di Perisai

1. **1 file HTML saja:** Buka **⋮ → Buka File HTML Lokal**, lalu pilih file `.html` milikmu.
2. **Proyek dengan CSS/JS/gambar terpisah:** Buka **⋮ → Buka Folder Proyek**, lalu pilih foldernya (termasuk hasil build `dist/` atau `web-build/`).
3. **Panduan & file demo bawaan di aplikasi:** Bisa dibuka kapan saja lewat **⋮ → Panduan Ekspor MP4** (tersedia tombol **Salin Kode** dan **Simpan Demo**).
4. **Tanpa ubah kode sama sekali:** Gunakan **⋮ → Rekam Tab**. Panel mengambangnya berada di jendela terpisah sehingga tidak ikut terekam di hasil video `.mp4`.
