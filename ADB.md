# Panduan Setup ADB untuk Perisai (`com.perisaibrowser`)

Perintah ini opsional untuk pemakaian pribadi — memberikan semua izin sistem sekaligus, membebaskan Perisai dari optimasi baterai, dan menjalankan kompilasi AOT (`speed`) agar aplikasi terasa paling cepat setelah memasang APK.

> **Syarat:** USB Debugging aktif di HP, perangkat terhubung ke komputer, dan APK Perisai (`com.perisaibrowser`) sudah terpasang.

## 1. Perintah Lengkap (Sekali Jalan)

```bash
PKG=com.perisaibrowser
adb shell pm grant $PKG android.permission.CAMERA
adb shell pm grant $PKG android.permission.RECORD_AUDIO
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow
adb shell dumpsys deviceidle whitelist +$PKG
adb shell cmd package compile -m speed -f $PKG
```

## 2. Keterangan Singkat

| Perintah | Fungsi |
|---|---|
| `pm grant ... CAMERA` | Izin kamera untuk situs web / WebRTC |
| `pm grant ... RECORD_AUDIO` | Izin mikrofon untuk situs & Rekam Tab dengan suara |
| `pm grant ... ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Izin lokasi untuk situs web |
| `pm grant ... POST_NOTIFICATIONS` | Izin notifikasi (Android 13+) untuk layanan latar belakang & jendela mengambang |
| `appops set ... SYSTEM_ALERT_WINDOW allow` | Izin *"Tampil di atas aplikasi lain"* untuk **Float Luar** |
| `dumpsys deviceidle whitelist +$PKG` | Kecualikan Perisai dari pembatasan baterai (Doze) |
| `cmd package compile -m speed -f $PKG` | Paksa kompilasi AOT penuh agar *startup* dan *scroll* lebih cepat |

## 3. Perintah Tambahan (Opsional)

Pasang APK hasil artifact GitHub Actions (`Perisai-R8-apk`) sekaligus dari terminal:

```bash
adb install -r app-release.apk
```

Cek mode kompilasi yang sedang dipakai:

```bash
adb shell dumpsys package com.perisaibrowser | grep -A 3 "Dexopt state"
```
