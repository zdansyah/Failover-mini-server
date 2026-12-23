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
- Hanya mendukung satu modem cadangan (HiFi Air atau Orbit, bukan dua-duanya).
- Belum diuji di Ubuntu asli: bagian `install` (systemd, systemd-resolved), `status`, `uninstall`, dan netplan.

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
