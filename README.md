# Failover mini server

Internet dua mini PC (Ubuntu) pindah otomatis dari **MyRepublic** (utama) ke **HiFi Air** (cadangan, pakai kuota), lalu balik lagi saat MyRepublic normal. Tiap mini PC cukup punya 1 port LAN.

```
Router MyRepublic (port LAN) ──┐
Modem HiFi Air (port LAN) ─────┤
Mini PC 1 ─────────────────────┼── Switch Tenda S105
Mini PC 2 ─────────────────────┘
```

Cukup satu kabel dari switch ke router MyRepublic. Dua kabel bikin jaringan muter.

## IP yang dipakai (contoh, sesuaikan)

| Alat | IP |
|---|---|
| Router MyRepublic | 192.168.1.1 |
| Modem HiFi Air | 192.168.1.2 |
| Mini PC 1 | 192.168.1.11 |
| Mini PC 2 | 192.168.1.12 |

IP `.2`, `.11` dan `.12` harus di luar rentang DHCP router.

## Pemasangan

1. **Modem HiFi**, sebelum dicolok ke switch: ganti IP LAN ke `192.168.1.2`, lalu matikan DHCP. Kalau portnya LAN/WAN, set ke mode LAN.
2. **Colok kabel** sesuai gambar.
3. **IP tetap** di tiap mini PC: ikuti `netplan-contoh.yaml` (Ubuntu Server). Kerjakan di dekat mini PC. `netplan try` mengembalikan setting lama kalau tidak dikonfirmasi dalam 2 menit.
4. **Pasang skrip** di tiap mini PC saat MyRepublic online:

   ```bash
   sudo bash failover.sh install 192.168.1.2
   ```

   Modem cadangan lain (Orbit, dll) juga bisa, asal punya port LAN dan IP LAN-nya bisa diganti. Tambahkan namanya:

   ```bash
   sudo bash failover.sh install 192.168.1.2 "Orbit"
   ```

## Perintah

```bash
sudo failover status      # jalur yang sedang dipakai dan log terakhir
sudo failover uninstall   # hapus dan kembalikan seperti semula
```

## Tes

Cabut listrik router MyRepublic, tunggu 30 detik, lalu `sudo failover status`. Nyalakan lagi, dan jalurnya balik sekitar 1 menit setelah internetnya normal.

## Cara kerja

Tiap 5 detik skrip mengetes internet lewat MyRepublic. Gagal 3 kali berturut-turut: pasang rute ke HiFi dengan metric 5. Sukses 12 kali berturut-turut: rute itu dihapus. Tes selalu lewat MyRepublic, jadi tidak memakan kuota HiFi.

## Aplikasi HP (Server Monitor)

Dashboard Android untuk memantau dua mini PC lewat SSH dan Tailscale. Tidak ada program yang dipasang di mini PC, dan koneksinya dilepas begitu aplikasi ditutup. Kodenya di folder `android/`.

1. Di tiap mini PC, pastikan SSH ada: `sudo apt install openssh-server`.
2. Di HP, pasang Tailscale dan login dengan akun yang sama.
3. Pasang APK dari folder [`apk/`](apk/), tekan **Tambah mini PC**, isi IP Tailscale, username, dan password Ubuntu. Password dipakai sekali untuk memasang kunci SSH milik HP, lalu tidak disimpan.

Yang bisa dilakukan: lihat internet yang dipakai, CPU, RAM, disk, suhu, dan riwayat pindah internet; lihat log dan restart container Docker atau app PM2; lihat port yang terbuka, programnya, dan sisa umur SSL tiap domain; mengetik perintah; restart mini PC (minta password tiap kali).

Yang perlu diketahui:

- Tidak ada notifikasi saat aplikasi ditutup. Riwayat pindahnya terbaca waktu dibuka lagi.
- Grafik hanya terisi selama aplikasi terbuka.
- Docker butuh user di grup `docker`, riwayat butuh grup `adm`. Aplikasi menampilkan perintahnya kalau belum.
- Layar port hanya membaca, tidak menutup apa pun. "Bisa dibuka dari perangkat lain" berarti dari WiFi rumah atau Tailscale; firewall mini PC dan router tidak ikut dicek.
- Domain dibaca dari pengaturan Nginx, Apache, atau Caddy di mini PC. Yang diatur di dalam Docker, misalnya Nginx Proxy Manager, tidak ikut terbaca.
- HP hilang: hapus baris yang berakhiran `pantau-mini-pc` di `~/.ssh/authorized_keys` tiap mini PC.

Merakit APK sendiri (butuh JDK 17+, Gradle 8.14, dan Android SDK 35):

```bash
cd android && gradle assembleDebug
```

Untuk versi yang bisa menimpa aplikasi lama, ikuti [`android/KUNCI-APK.md`](android/KUNCI-APK.md).

## Batasan

- Koneksi yang sedang jalan putus sebentar saat pindah.
- Hanya mini PC yang pindah otomatis, HP dan laptop tidak.
- Hanya IPv4.
- S105 mentok di 100 Mbps.
