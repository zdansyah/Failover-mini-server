package id.failover.pantau.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Keadaan satu mini PC, hasil membaca keluaran Perintah.status(). */
public class Status {
    public enum Jalur { UTAMA, CADANGAN, LAIN, TIDAK_ADA }

    public static class Kejadian {
        public enum Jenis { PINDAH, BALIK, MASALAH, MULAI }

        public final long detik;
        public final Jenis jenis;
        public final String pesan;

        Kejadian(long detik, Jenis jenis, String pesan) {
            this.detik = detik;
            this.jenis = jenis;
            this.pesan = pesan;
        }
    }

    public boolean failoverTerpasang;
    public boolean serviceAktif;
    public Jalur jalur = Jalur.TIDAK_ADA;
    public String gateway = "";
    public String namaCadangan = "Cadangan";
    /** Persen, atau -1 kalau tidak diketahui. */
    public int ram = -1, disk = -1, cpu = -1;
    /** Derajat Celsius, atau -1. */
    public int suhu = -1;
    public long nyalaDetik = -1;
    /** Terbaru lebih dulu. null kalau riwayat tidak diminta. */
    public List<Kejadian> riwayat;
    /** User SSH tidak boleh membaca log sistem. */
    public boolean riwayatDitolak;

    /** User baru dimasukkan ke grup (misalnya docker), tapi sesi SSH ini dibuka sebelum itu. */
    public boolean grupBasi;

    long cpuTotal, cpuSantai;

    public static Status baca(String keluaran, Status sebelumnya) {
        Map<String, List<String>> bagian = new HashMap<>();
        List<String> kini = new ArrayList<>();
        for (String b : keluaran.split("\r?\n")) {
            if (b.startsWith("@@")) bagian.put(b.substring(2).trim(), kini = new ArrayList<>());
            else if (!b.trim().isEmpty()) kini.add(b.trim());
        }
        Status s = new Status();
        s.bacaJalur(ambil(bagian, "conf"), ambil(bagian, "rute"));
        s.serviceAktif = ambil(bagian, "service").contains("active");
        List<String> grup = ambil(bagian, "grup");
        s.grupBasi = grup.size() == 2 && !kata(grup.get(0)).equals(kata(grup.get(1)));
        s.bacaMem(ambil(bagian, "mem"));
        s.bacaCpu(ambil(bagian, "cpu"), sebelumnya);
        s.bacaSuhu(ambil(bagian, "suhu"));
        for (String b : ambil(bagian, "nyala")) s.nyalaDetik = (long) angka(b.split("\\s+")[0], -1);
        for (String b : ambil(bagian, "disk")) {
            String[] k = b.split("\\s+");
            if (k.length >= 5) s.disk = (int) angka(k[4].replace("%", ""), -1);
        }
        if (bagian.containsKey("riwayat")) s.bacaRiwayat(ambil(bagian, "riwayat"));
        return s;
    }

    private static List<String> ambil(Map<String, List<String>> m, String k) {
        List<String> v = m.get(k);
        return v == null ? Collections.<String>emptyList() : v;
    }

    private static Set<String> kata(String s) {
        return new HashSet<>(Arrays.asList(s.split("\\s+")));
    }

    private static double angka(String s, double gagal) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return gagal;
        }
    }

    private void bacaJalur(List<String> conf, List<String> rute) {
        String gw1 = "", gw2 = "";
        for (String b : conf) {
            int i = b.indexOf('=');
            if (i < 0) continue;
            String isi = b.substring(i + 1).replace("\"", "").trim();
            switch (b.substring(0, i)) {
                case "GW1": gw1 = isi; break;
                case "GW2": gw2 = isi; break;
                case "NAME2": if (!isi.isEmpty()) namaCadangan = isi; break;
                default: break;
            }
        }
        failoverTerpasang = !gw1.isEmpty() && !gw2.isEmpty();

        // sama seperti kernel: metric terkecil yang dipakai, tanpa metric berarti 0
        long terkecil = Long.MAX_VALUE;
        for (String b : rute) {
            if (b.contains("linkdown") || b.contains(" dead")) continue;
            String[] k = b.split("\\s+");
            String via = "";
            long metric = 0;
            for (int i = 0; i + 1 < k.length; i++) {
                if (k[i].equals("via")) via = k[i + 1];
                if (k[i].equals("metric")) metric = (long) angka(k[i + 1], 0);
            }
            if (metric < terkecil) {
                terkecil = metric;
                gateway = via;
                jalur = Jalur.LAIN;
            }
        }
        if (failoverTerpasang && jalur == Jalur.LAIN) {
            if (gateway.equals(gw2)) jalur = Jalur.CADANGAN;
            else if (gateway.equals(gw1)) jalur = Jalur.UTAMA;
        }
    }

    private void bacaMem(List<String> baris) {
        double total = 0, sisa = -1;
        for (String b : baris) {
            String[] k = b.split("\\s+");
            if (k.length < 2) continue;
            if (k[0].equals("MemTotal:")) total = angka(k[1], 0);
            if (k[0].equals("MemAvailable:")) sisa = angka(k[1], -1);
        }
        if (total > 0 && sisa >= 0) ram = (int) Math.round(100 * (total - sisa) / total);
    }

    private void bacaCpu(List<String> baris, Status dulu) {
        if (baris.isEmpty()) return;
        String[] k = baris.get(0).split("\\s+");
        // user nice system idle iowait irq softirq steal. guest sudah termasuk di user.
        for (int i = 1; i < k.length && i <= 8; i++) {
            long v = (long) angka(k[i], 0);
            cpuTotal += v;
            if (i == 4 || i == 5) cpuSantai += v;
        }
        // pemakaian CPU adalah selisih dua pembacaan
        if (dulu != null && dulu.cpuTotal > 0 && cpuTotal > dulu.cpuTotal) {
            double t = cpuTotal - dulu.cpuTotal, i = cpuSantai - dulu.cpuSantai;
            cpu = (int) Math.max(0, Math.min(100, Math.round(100 * (t - i) / t)));
        }
    }

    private void bacaSuhu(List<String> baris) {
        int terbaik = 0;
        for (String b : baris) {
            int i = b.lastIndexOf(' ');
            if (i < 0) continue;
            String nama = b.substring(0, i);
            int c = (int) Math.round(angka(b.substring(i + 1), 0) / 1000);
            if (c <= 0 || c > 130) continue;
            int bobot = nama.equals("x86_pkg_temp") || nama.equals("coretemp") || nama.equals("k10temp") ? 3
                    : nama.contains("cpu") ? 2 : nama.equals("acpitz") ? 1 : 0;
            if (bobot > terbaik) {
                terbaik = bobot;
                suhu = c;
            }
        }
    }

    private void bacaRiwayat(List<String> baris) {
        riwayat = new ArrayList<>();
        for (String b : baris) {
            if (b.contains("insufficient permissions") || b.contains("not seeing messages from other users")) {
                riwayatDitolak = true;
            }
            // 1766500000.123456 namapc failover[123]: pesan
            int titik = b.indexOf(": ");
            String[] k = b.split("\\s+", 4);
            if (titik < 0 || k.length < 4 || !k[2].startsWith("failover[")) continue;
            long detik = (long) angka(k[0], 0);
            String m = b.substring(titik + 2).trim();
            if (detik <= 0) continue;
            Kejadian.Jenis j;
            if (m.startsWith("Mulai:")) {
                j = Kejadian.Jenis.MULAI;
                m = "Failover mulai berjalan";
            } else if (m.contains("-> pindah ke")) {
                j = Kejadian.Jenis.PINDAH;
            } else if (m.contains("-> balik ke")) {
                j = Kejadian.Jenis.BALIK;
            } else {
                j = Kejadian.Jenis.MASALAH;
            }
            riwayat.add(0, new Kejadian(detik, j, m));
        }
    }
}
