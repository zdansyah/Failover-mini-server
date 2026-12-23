# Kunci tanda tangan APK Server Monitor

Android hanya mau menimpa aplikasi lama kalau versi barunya ditandatangani dengan kunci yang sama. Kalau kuncinya hilang, aplikasi lama harus dihapus dulu, lalu semua mini PC ditambahkan ulang.

Kuncinya **tidak ada di repo ini**. Kamu menyimpannya sendiri dalam `kunci-server-monitor.zip`, yang isinya:

| File | Gunanya |
|---|---|
| `pantau.jks` | kuncinya |
| `sandi.txt` | sandi pembuka kunci |
| `KUNCI-APK.md` | panduan ini |

## Menyimpan

1. Unduh `kunci-server-monitor.zip`. Tidak perlu dibuka atau dipasang di HP.
2. Simpan di **dua tempat**, misalnya Google Drive pribadi dan flashdisk.
3. Jangan taruh di GitHub, grup WhatsApp, atau folder yang dibagikan. Siapa pun yang memegangnya bisa membuat APK palsu yang diterima HP sebagai update aplikasi ini.

Kunci ini bukan kunci SSH, jadi tidak bisa dipakai untuk masuk ke mini PC.

## Memakainya saat minta versi baru ke Claude

Kalau sesinya baru, lampirkan `kunci-server-monitor.zip` lalu tulis:

> Rakit APK versi baru pakai kunci di zip ini. Ikuti `android/KUNCI-APK.md`, dan jangan masukkan kuncinya ke repo.

## Merakit sendiri

Butuh JDK 17 ke atas, Gradle 8.14, dan Android SDK 35.

1. Ekstrak zip ke folder di luar repo, misalnya `~/kunci-apk`.
2. Naikkan `versionCode` dan `versionName` di `android/app/build.gradle`.
3. Jalankan dari folder repo:

```bash
export PANTAU_KEYSTORE="$HOME/kunci-apk/pantau.jks" PANTAU_KEYSTORE_PASSWORD="$(cat "$HOME/kunci-apk/sandi.txt")"
cd android && gradle assembleRelease
```

Hasilnya di `android/app/build/outputs/apk/release/app-release.apk`.

## Memastikan kuncinya benar

```bash
apksigner verify --print-certs app-release.apk
```

Baris SHA-256 yang pertama harus sama dengan ini:

```
8fc15440a34a80f9efe830bdfa98c4819844e7644316915a6a32b7e40c0e1b18
```

Sidik jari ini boleh dilihat siapa saja, bukan rahasia.
