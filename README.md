# Failover mini server

Internet mini PC Ubuntu pindah otomatis dari **MyRepublic** (utama) ke **modem cadangan** berkuota seperti Orbit, lalu balik lagi saat MyRepublic normal. Tiap mini PC cukup punya 1 port LAN.

```
Router MyRepublic (port LAN) ──┐
Modem cadangan (port LAN) ─────┤
Mini PC 1 ─────────────────────┼── Switch (Tenda S105)
Mini PC 2 ─────────────────────┘
```

Cukup satu kabel dari switch ke router MyRepublic. Dua kabel bikin jaringan muter.

## Hasil di alat asli

Sudah jalan di dua mini PC (LENOVO dan Intel NUC) dengan modem Orbit Huawei. Waktunya dicatat di LENOVO dengan Ubuntu 24.04:

| Kejadian | Lama |
|---|---|
| Kabel MyRepublic dicabut, pindah ke Orbit | sekitar 29 detik |
| Kabel dicolok lagi, balik ke MyRepublic | sekitar 58 detik |

Tampilannya di aplikasi Server Monitor: saat memakai Orbit, riwayatnya, lalu setelah kembali ke MyRepublic.

![Server Monitor saat pindah ke Orbit, riwayat perpindahan, dan setelah kembali ke MyRepublic](docs/server-monitor.png)

## IP yang dipakai (contoh, sesuaikan)

| Alat | IP |
|---|---|
| Router MyRepublic | 192.168.1.1 |
| Modem cadangan | 192.168.1.2 |
| Mini PC 1 | 192.168.1.11 |
| Mini PC 2 | 192.168.1.14 |

IP `.2`, `.11` dan `.14` harus di luar rentang DHCP router, supaya tidak dipakai HP atau laptop.

## Pemasangan

### 1. Atur modem cadangan

Lakukan dari WiFi modem itu, **sebelum** kabelnya dicolok ke switch. Urutannya penting:

1. Port LAN/WAN: set ke mode LAN. Di modem Huawei ada di **Pengaturan Jaringan → Ethernet**.
2. IP LAN: ganti ke `192.168.1.2`. Di modem Huawei ada di **Lanjutan → Router → DHCP**. Sambungkan ulang WiFi, lalu buka `http://192.168.1.2`.
3. DHCP: matikan **paling akhir**. Setelah ini HP tidak dapat IP lagi dari modem itu, jadi pengaturannya susah dibuka sebelum kabelnya dicolok ke switch.

Kalau ada tombol IPv6, matikan juga. Kalau tidak ada, HP dan alat lain di rumah mungkin ikut memakai kuotanya, jadi pantau pemakaiannya.

### 2. Colok kabel

Ikuti gambar di atas, lalu cek dari mini PC. Harus dibalas:

```bash
ping -c 2 192.168.1.2
```

### 3. IP tetap di tiap mini PC

Ikuti `netplan-contoh.yaml` (Ubuntu Server). Kerjakan di dekat mini PC, dan pakai `sudo netplan try`. Setting lama kembali sendiri kalau tidak dikonfirmasi dalam 2 menit.

### 4. Pasang skrip di tiap mini PC

MyRepublic harus sedang online:

```bash
git clone https://github.com/zdansyah/Failover-mini-server.git
cd Failover-mini-server
sudo bash failover.sh install 192.168.1.2 "Orbit"
```

Ganti `"Orbit"` dengan nama modemmu. Kalau ada yang kurang, skrip menolak dan menyebutkan sebabnya sebelum mengubah apa pun.

## Perintah

```bash
sudo failover status      # jalur yang sedang dipakai dan log terakhir
sudo failover uninstall   # hapus dan kembalikan seperti semula
```

## Tes

Cabut kabel MyRepublic dari switch, tunggu 1 menit, lalu `sudo failover status`. Colok lagi, dan jalurnya balik sekitar 1 menit setelah internetnya normal.

## Kalau bermasalah

| Gejala | Biasanya karena |
|---|---|
| `192.168.1.2` tidak bisa di-ping | Port modem masih mode WAN, atau IP LAN-nya belum diganti |
| Modem malah dapat IP dari MyRepublic | Port modem masih mode WAN |
| Halaman modem tidak terbuka dari WiFi-nya | DHCP sudah mati. Isi IP manual di HP, atau reset modemnya |
| `IPv6 dari router masih aktif` | `accept-ra: false` belum ada di netplan |
| `rute utama bermetrik 0` | `metric: 100` belum ada di netplan |

## Cara kerja

Tiap 5 detik skrip mengetes internet lewat MyRepublic. Gagal 3 kali berturut-turut: pasang rute ke modem cadangan dengan metric 5. Sukses 12 kali berturut-turut: rute itu dihapus. Tes selalu lewat MyRepublic, jadi hampir tidak memakan kuota cadangan.

## Aplikasi HP (Server Monitor)

Dashboard Android untuk memantau dua mini PC lewat SSH. Di WiFi rumah memakai IP rumah, di luar rumah memakai Tailscale. Tidak ada program yang dipasang di mini PC, dan koneksinya dilepas begitu aplikasi ditutup.

1. Di tiap mini PC, pastikan SSH ada: `sudo apt install openssh-server`.
2. Di HP, pasang Tailscale dan login dengan akun yang sama. Kalau hanya dipakai di rumah, langkah ini boleh dilewati.
3. Pasang APK dari folder [`apk/`](apk/), tekan **Tambah mini PC**, isi IP Tailscale, username, dan password Ubuntu. IP di rumah terisi sendiri setelah tersambung. Tanpa Tailscale, isi IP di rumah saja. Password dipakai sekali untuk memasang kunci SSH milik HP, lalu tidak disimpan.

Yang bisa dilakukan: lihat internet yang dipakai, CPU, RAM, disk, suhu, dan riwayat pindah internet; lihat log dan restart container Docker atau app PM2; lihat port yang terbuka, programnya, dan sisa umur SSL tiap domain; mengetik perintah; restart mini PC (minta password tiap kali).

Yang perlu diketahui:

- Tidak ada notifikasi saat aplikasi ditutup. Riwayat pindahnya terbaca waktu dibuka lagi.
- Grafik hanya terisi selama aplikasi terbuka.
- Docker butuh user di grup `docker`, riwayat butuh grup `adm`. Aplikasi menampilkan perintahnya kalau belum.
- Layar port hanya membaca, tidak menutup apa pun. "Bisa dibuka dari perangkat lain" berarti dari WiFi rumah atau Tailscale; firewall mini PC dan router tidak ikut dicek.
- Domain dibaca dari pengaturan Nginx, Apache, atau Caddy di mini PC. Yang diatur di dalam Docker, misalnya Nginx Proxy Manager, tidak ikut terbaca.
- HP hilang: hapus baris yang berakhiran `pantau-mini-pc` di `~/.ssh/authorized_keys` tiap mini PC.

Ikon aplikasinya dari Lucide dan Simple Icons, lisensinya di [`apk/LISENSI-IKON.txt`](apk/LISENSI-IKON.txt).

## Batasan

- Koneksi yang sedang jalan putus sebentar saat pindah.
- Hanya mini PC yang pindah otomatis, HP dan laptop tidak.
- Hanya satu modem cadangan.
- Hanya IPv4.
- S105 mentok di 100 Mbps.
