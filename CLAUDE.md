# Konteks untuk Claude Code

Jawab dalam bahasa Indonesia santai, langkah demi langkah. Pemilik repo masih pemula soal server.

## Kondisi
- 2 mini PC, Ubuntu, masing-masing 1 port LAN, diakses dari luar lewat Tailscale.
- MyRepublic = internet utama. HiFi Air = cadangan, berbasis kuota, jadi hanya dipakai saat utama mati.
- Semua lewat kabel LAN dengan switch Tenda S105 (rencana, cek dulu sudah terpasang atau belum).
- IP di README adalah contoh. Tipe modem HiFi, nama port LAN, dan versi Ubuntu (Server/Desktop) belum diketahui.

## Status
- Sudah diuji di simulasi network namespace: internet utama putus, router utama mati total, rute terhapus paksa, dan balik ke utama. Pindah sekitar 25 detik, balik sekitar 60 detik.
- Juga sudah diuji di simulasi: crash saat memakai cadangan, salah IP saat install, ping diblokir, cadangan tanpa internet, dan kabel mini PC dicabut.
- Aplikasi Android sudah diuji di emulator (Android 11) lawan mini PC simulasi: pasang kunci lewat password, dashboard, deteksi pindah internet, Docker, PM2, layar SSH, layar port, tema, dan update sampai 1.2. Dashboard sudah jalan di HP dan mini PC asli pemilik lewat Tailscale (failover belum dipasang di sana). Layar lain belum diuji di HP asli. Restart mini PC baru diuji dengan perintah reboot tiruan.
- Hanya mendukung satu modem cadangan (HiFi Air atau Orbit, bukan dua-duanya).
- Belum diuji di Ubuntu asli: bagian `install` (systemd, systemd-resolved), `status`, `uninstall`, dan netplan.

## Aplikasi Android (`android/`)
- Java tanpa library UI, SSH pakai jsch. `core/` tidak bergantung ke Android, jadi bisa dites di JVM.
- Pilihan pemilik: APK saja, tanpa VPS, tanpa bot, tanpa program tambahan di mini PC. Tampilan mengikuti contoh gambar (kartu putih, aksen biru), dengan tema terang dan gelap.
- Pengecekan rutin (`Perintah.status`) harus tetap ringan: cuma baca `/proc`, `/sys`, dan rute. Docker dan PM2 hanya dipanggil saat layarnya dibuka, dan PM2 tidak boleh dipanggil kalau daemonnya mati (perintah pm2 akan menyalakannya).
- Layar port (`Perintah.port`, `InfoPort`) juga hanya dipanggil saat dibuka, tanpa sudo. Pemilik ingin tampilan tambahan tetap bersih dan simpel: satu nama dan satu keterangan pendek per baris, tanpa paragraf penjelasan.
- Teks log di `failover.sh` dibaca oleh `Status.bacaRiwayat`. Kalau teksnya diubah, ubah juga di sana.
- Tampilan gagal dan kosong ikut dipotret di `TampilanTest.semuaGagal`. Potret diambil setelah digambar beberapa kali, karena kartu Internet pernah memudar sejak gambar kedua dan tes lama tidak melihatnya.
- Tes: `gradle :app:testDebugUnitTest`. Potret layar tersimpan di `android/app/build/potret`.
- Kunci tanda tangan APK rilis tidak ada di repo. Pemilik menyimpannya di `kunci-server-monitor.zip`, minta file itu sebelum merakit versi baru dan ikuti `android/KUNCI-APK.md`. APK dengan kunci lain tidak bisa menimpa yang lama, harus hapus aplikasinya dulu.

## Aturan
- Jangan ubah netplan, rute, atau service jaringan tanpa persetujuan. Salah IP bisa memutus akses jarak jauh, termasuk sesi ini.
- Pakai `netplan try`, bukan `netplan apply`.
- Kerjakan satu mini PC sampai lolos tes, baru yang kedua.
- Rute default utama harus punya metric lebih besar dari 5. Rute statis netplan tanpa `metric` bernilai 0 dan membuat failover tidak bekerja.
- IP di `TARGETS` pada `failover.sh` tidak boleh dipakai sebagai DNS.

## Langkah berikutnya
1. Jalankan `ip route`, `ip -br addr`, `ls /etc/netplan`, `lsb_release -a` di tiap mini PC.
2. Isi netplan sesuai hasilnya.
3. Pasang dan tes failover.
