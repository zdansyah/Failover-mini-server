# Konteks untuk Claude Code

Jawab dalam bahasa Indonesia santai, langkah demi langkah. Pemilik repo masih pemula soal server.

## Kondisi
- 2 mini PC, Ubuntu, masing-masing 1 port LAN, diakses dari luar lewat Tailscale.
- MyRepublic = internet utama. Orbit = cadangan, berbasis kuota, jadi hanya dipakai saat utama mati.
- Semua lewat kabel LAN dengan switch Tenda S105, sudah terpasang.
- Mini PC pemilik: LENOVO 16GB (port LAN `enp0s31f6`, login `root`) dan Intel NUC.
- MyRepublic = 192.168.1.1 (sudah dipastikan, dan memberi IPv6). Saat MyRepublic mati, pemilik memakai modem Orbit lewat gateway 192.168.1.2.
- LENOVO: Ubuntu 24.04.5, IP tetap 192.168.1.11 dan IPv6 router mati lewat `/etc/netplan/99-failover.yaml` (berhasil dengan `netplan try`), ada Docker dan Tailscale.
- DHCP router MyRepublic memakai IP rendah (.4, .6, .12, .14, .18, .25 terpakai), jadi `.2` dan `.11` bisa bentrok sampai rentangnya digeser. `.12` sudah dipakai alat lain, jangan dipakai untuk Intel NUC. NUC ada di `.14`.
- Orbit (Huawei, 4G Telkomsel, kuota kecil) sudah menjawab di `192.168.1.2` dari LENOVO. Halamannya bisa dibuka dari WiFi MyRepublic di `http://192.168.1.2`. Port-nya harus mode LAN, kalau mode WAN Orbit cuma meneruskan MyRepublic.
- IP mini PC di README adalah contoh.

## Status
- Sudah diuji di simulasi network namespace: internet utama putus, router utama mati total, rute terhapus paksa, dan balik ke utama. Pindah sekitar 25 detik, balik sekitar 60 detik.
- Juga sudah diuji di simulasi: crash saat memakai cadangan, salah IP saat install, ping diblokir, cadangan tanpa internet, dan kabel mini PC dicabut.
- Aplikasi Android sudah diuji di emulator (Android 11) lawan mini PC simulasi: pasang kunci lewat password, dashboard, deteksi pindah internet, Docker, PM2, layar SSH, layar port, tema, dan update sampai 1.3. Di HP dan mini PC asli pemilik lewat Tailscale, yang sudah terlihat jalan: dashboard, SSH, dan log PM2, juga nama internet saat pindah ke Orbit. Restart mini PC baru diuji dengan perintah reboot tiruan.
- Hanya mendukung satu modem cadangan (HiFi Air atau Orbit, bukan dua-duanya).
- LENOVO asli (Ubuntu 24.04.5) lolos tes: `install`, `status`, pindah ke Orbit sekitar 29 detik setelah kabel dicabut, balik ke MyRepublic sekitar 58 detik setelah dicolok.
- Intel NUC (port `enp3s0`, login `root`): failover pindah dan balik lolos, lalu IP tetap 192.168.1.14 dan IPv6 router mati lewat `/etc/netplan/99-failover.yaml` (berhasil dengan `netplan try`).
- Orbit ikut menyebarkan IPv6 ke jaringan rumah, jadi alat lain bisa memakai kuotanya walau MyRepublic hidup. Menu Orbit tidak punya tombol IPv6, dan profil APN (`TELKOMSEL HOME`, APN `home`) tidak punya pilihan IPv4. Jangan matikan IPv6 di MyRepublic, karena alat lain malah hanya punya IPv6 dari Orbit.
- `uninstall` belum diuji di Ubuntu asli.

## Aplikasi Android (`android/`)
- Java tanpa library UI, SSH pakai jsch. `core/` tidak bergantung ke Android, jadi bisa dites di JVM.
- Pilihan pemilik: APK saja, tanpa VPS, tanpa bot, tanpa program tambahan di mini PC. Tampilan mengikuti contoh gambar (kartu putih, aksen biru), dengan tema terang dan gelap.
- Pengecekan rutin (`Perintah.status`) harus tetap ringan: cuma baca `/proc`, `/sys`, dan rute. Docker dan PM2 hanya dipanggil saat layarnya dibuka, dan PM2 tidak boleh dipanggil kalau daemonnya mati (perintah pm2 akan menyalakannya).
- Layar port (`Perintah.port`, `InfoPort`) juga hanya dipanggil saat dibuka, tanpa sudo. Pemilik ingin tampilan tambahan tetap bersih dan simpel: satu nama dan satu keterangan pendek per baris, tanpa paragraf penjelasan.
- Teks log di `failover.sh` dibaca oleh `Status.bacaRiwayat`. Kalau teksnya diubah, ubah juga di sana.
- `core/Rapi.java` merapikan keluaran SSH (tabel dirapatkan dan digeser, bukan dilipat) dan log (bagian berulang digabung).
- Tampilan gagal dan kosong ikut dipotret di `TampilanTest.semuaGagal`. Potret diambil setelah digambar beberapa kali, karena kartu Internet pernah memudar sejak gambar kedua dan tes lama tidak melihatnya.
- Tes: `gradle :app:testDebugUnitTest`. Potret layar tersimpan di `android/app/build/potret`.
- Kunci tanda tangan APK rilis tidak ada di repo. Pemilik menyimpannya di `kunci-server-monitor.zip`, minta file itu sebelum merakit versi baru dan ikuti `android/KUNCI-APK.md`. APK dengan kunci lain tidak bisa menimpa yang lama, harus hapus aplikasinya dulu.

## Aturan
- Repo ini publik. Jangan tulis kunci, password, IP Tailscale, alamat MAC, IMEI, atau email pemilik di file mana pun.
- Jangan ubah netplan, rute, atau service jaringan tanpa persetujuan. Salah IP bisa memutus akses jarak jauh, termasuk sesi ini.
- Pakai `netplan try`, bukan `netplan apply`.
- Kerjakan satu mini PC sampai lolos tes, baru yang kedua.
- IPv6 dari router harus dimatikan di port LAN (`accept-ra: false`), karena failover hanya memindah IPv4.
- Rute default utama harus punya metric lebih besar dari 5. Rute statis netplan tanpa `metric` bernilai 0 dan membuat failover tidak bekerja.
- IP di `TARGETS` pada `failover.sh` tidak boleh dipakai sebagai DNS.

## Langkah berikutnya
1. LENOVO dan Intel NUC selesai.
2. Orbit (192.168.1.2): ukur dulu pemakaian data di Beranda selama 30 menit saat MyRepublic hidup. Kalau naik banyak, cari cara menahan IPv6-nya.
3. Router MyRepublic: geser rentang DHCP mulai dari .100, supaya `.2`, `.11`, dan `.14` tidak bentrok.
