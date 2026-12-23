package id.failover.pantau;

import java.io.IOException;
import java.util.ArrayDeque;

import id.failover.pantau.core.Perangkat;
import id.failover.pantau.core.Perintah;
import id.failover.pantau.core.SshGagal;
import id.failover.pantau.core.Status;

/** Mengecek satu mini PC berulang-ulang selama aplikasi terlihat, dan menyimpan hasil terakhirnya. */
class Pantauan {
    enum Keadaan { MENYAMBUNG, ONLINE, OFFLINE }

    static class Sampel {
        final long ms;
        final int cpu, ram, disk, suhu;

        Sampel(long ms, Status s) {
            this.ms = ms;
            cpu = s.cpu;
            ram = s.ram;
            disk = s.disk;
            suhu = s.suhu;
        }
    }

    private static final long SEJAM = 3_600_000L;

    // Semua di bawah ini hanya diubah dan dibaca di thread utama.
    final Perangkat p;
    Keadaan keadaan = Keadaan.MENYAMBUNG;
    /** Hasil terakhir yang berhasil, atau null. */
    Status status;
    IOException galat;
    final ArrayDeque<Sampel> sampel = new ArrayDeque<>();

    private final App app;
    private Pekerja pekerja;

    Pantauan(App app, Perangkat p) {
        this.app = app;
        this.p = p;
    }

    void mulai() {
        if (pekerja != null) return;
        keadaan = Keadaan.MENYAMBUNG;
        pekerja = new Pekerja();
        pekerja.start();
    }

    void berhenti() {
        if (pekerja != null) pekerja.berhenti();
        pekerja = null;
    }

    private class Pekerja extends Thread {
        private volatile boolean jalan = true;

        Pekerja() {
            super("pantau-" + p.nama);
            setDaemon(true);
        }

        synchronized void berhenti() {
            jalan = false;
            notifyAll();
        }

        private synchronized void tunggu() throws InterruptedException {
            if (jalan) wait(app.jedaMs());
        }

        private void kabarkan(Runnable r) {
            app.utama.post(() -> {
                if (!jalan) return;
                r.run();
                app.kabari();
            });
        }

        @Override
        public void run() {
            Status s = null;
            int gagal = 0;
            boolean grupSudahDiulang = false;
            long riwayatTerakhir = 0;
            try {
                while (jalan) {
                    try {
                        // riwayat lebih berat dibaca, jadi cukup tiap 30 detik
                        boolean riwayat = System.nanoTime() - riwayatTerakhir > 30_000_000_000L || riwayatTerakhir == 0;
                        Status baru = Status.baca(app.ssh(p)
                                .jalankan(Perintah.status(riwayat), 15000).keluaran, s);
                        if (baru.grupBasi && !grupSudahDiulang) {
                            // grup Linux hanya dimuat saat login, jadi sambung ulang supaya berlaku
                            grupSudahDiulang = true;
                            app.ssh(p).tutup();
                            continue;
                        }
                        if (!baru.grupBasi) grupSudahDiulang = false;
                        if (riwayat) riwayatTerakhir = System.nanoTime();
                        else if (s != null) baru.riwayat = s.riwayat;
                        // baru pindah jalur: baca riwayatnya di putaran berikut
                        if (s != null && baru.jalur != s.jalur) riwayatTerakhir = 0;
                        s = baru;
                        gagal = 0;
                        kabarkan(() -> terima(baru));
                    } catch (IOException e) {
                        // SSH memang putus saat internet pindah jalur, jadi coba sekali lagi sebelum dianggap mati
                        boolean ulangi = ++gagal == 1 && s != null;
                        kabarkan(() -> {
                            galat = e;
                            keadaan = ulangi ? Keadaan.MENYAMBUNG : Keadaan.OFFLINE;
                        });
                        if (ulangi) continue;
                    }
                    tunggu();
                }
            } catch (InterruptedException ignored) {
                // selesai
            }
        }
    }

    void terima(Status s) {
        long kini = System.currentTimeMillis();
        status = s;
        keadaan = Keadaan.ONLINE;
        galat = null;
        sampel.add(new Sampel(kini, s));
        while (sampel.peek().ms < kini - SEJAM) sampel.poll();
    }

    String namaKeadaan() {
        if (keadaan == Keadaan.ONLINE) return "Online";
        if (keadaan == Keadaan.MENYAMBUNG) return "Menyambung…";
        SshGagal.Sebab b = galat instanceof SshGagal ? ((SshGagal) galat).sebab : null;
        return b == SshGagal.Sebab.LOGIN_DITOLAK ? "Login ditolak"
                : b == SshGagal.Sebab.IDENTITAS_BERUBAH ? "Identitas berubah" : "Tidak terjangkau";
    }

    /** Nama internet yang sedang dipakai, atau "" kalau belum tahu. */
    String internet() {
        if (keadaan == Keadaan.OFFLINE || status == null) return "";
        switch (status.jalur) {
            case UTAMA: return "MyRepublic";
            case CADANGAN: return status.namaCadangan;
            case LAIN: return status.gateway.isEmpty() ? "Terhubung" : status.gateway;
            default: return "Tanpa internet";
        }
    }

    boolean pakaiCadangan() {
        return keadaan != Keadaan.OFFLINE && status != null && status.jalur == Status.Jalur.CADANGAN;
    }

    /** Internetnya jalan, tapi namanya tidak diketahui karena failover belum dipasang. */
    boolean internetTanpaNama() {
        return keadaan != Keadaan.OFFLINE && status != null && status.jalur == Status.Jalur.LAIN;
    }

    /** Perlu disambungkan lagi oleh pengguna, tidak akan pulih sendiri. */
    boolean perluSambungLagi() {
        SshGagal.Sebab b = keadaan == Keadaan.OFFLINE && galat instanceof SshGagal ? ((SshGagal) galat).sebab : null;
        return b == SshGagal.Sebab.LOGIN_DITOLAK || b == SshGagal.Sebab.IDENTITAS_BERUBAH;
    }

    /** Hal yang perlu diketahui pengguna, atau "". */
    String masalah() {
        if (keadaan == Keadaan.OFFLINE) {
            if (!(galat instanceof SshGagal)) return String.valueOf(galat.getMessage());
            switch (((SshGagal) galat).sebab) {
                case LOGIN_DITOLAK:
                    return "Mini PC tidak mengenal HP ini. Sambungkan lagi pakai password.";
                case IDENTITAS_BERUBAH:
                    return "Yang menjawab bukan mini PC yang dulu. Sambungkan lagi hanya kalau Ubuntu habis diinstall ulang.";
                default:
                    return "Mini PC mati, internet rumah putus, atau Tailscale belum nyala.";
            }
        }
        if (status == null) return "";
        if (!status.failoverTerpasang) return "Failover belum dipasang";
        if (!status.serviceAktif) return "Failover mati";
        if (status.jalur == Status.Jalur.TIDAK_ADA) return "Mini PC tidak punya jalur internet";
        return "";
    }
}
