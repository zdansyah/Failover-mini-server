package id.failover.pantau.core;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Port yang sedang dibuka di mini PC beserta programnya, dan domain beserta umur SSL-nya. */
public class InfoPort {
    /** Dari mana port bisa dibuka. Urut dari yang paling tertutup. */
    public enum Akses { DALAM, TAILSCALE, RUMAH, SEMUA }

    public static class Port {
        public int nomor;
        public boolean udp;
        public Akses akses = Akses.DALAM;
        /** Kosong kalau tidak diketahui. */
        public String program = "";
        /** Misalnya "Docker" atau "PM2", kosong kalau program biasa. */
        public String asal = "";
        /** Kegunaan umum nomor port ini, misalnya "HTTPS". */
        public String umum = "";
        /** Layanan yang sebaiknya tidak bisa dibuka dari perangkat lain. */
        public boolean rawan;
    }

    public static class Domain {
        public enum Ssl { ADA, TIDAK_ADA, TIDAK_TERBACA }

        public String nama = "";
        public Ssl ssl = Ssl.TIDAK_ADA;
        /** Kapan SSL habis, dalam milidetik. */
        public long habis;

        /** Negatif kalau sudah lewat. */
        public long sisaHari(long kini) {
            return Math.floorDiv(habis - kini, 86400000L);
        }
    }

    public boolean tanpaSs;
    public final List<Port> port = new ArrayList<>();
    public final List<Domain> domain = new ArrayList<>();

    private static final Pattern PROSES = Pattern.compile("users:\\(\\(\"([^\"]*)\",pid=(\\d+)");
    private static final Pattern CGROUP = Pattern.compile("cgroup:(\\S+)");
    private static final Pattern PORT_DOCKER = Pattern.compile(":(\\d+)(?:-(\\d+))?->\\S*/(tcp|udp)");
    private static final Pattern SCOPE_DOCKER = Pattern.compile("docker[-/]([0-9a-f]{12})");

    private static final Map<Integer, String> UMUM = new HashMap<>();
    private static final Map<Integer, String> RAWAN = new HashMap<>();

    static {
        String[] u = {"22 SSH", "25 Email", "53 DNS", "67 DHCP", "68 DHCP", "80 HTTP", "111 RPC", "123 Jam", "139 Berbagi file",
                "443 HTTPS", "445 Berbagi file", "546 DHCP", "631 Printer", "2049 Berbagi file", "5353 Pencarian perangkat",
                "8123 Home Assistant", "9443 Portainer", "32400 Plex", "41641 Tailscale"};
        for (String x : u) UMUM.put(Integer.parseInt(x.split(" ")[0]), x.substring(x.indexOf(' ') + 1));
        String[] r = {"23 Telnet", "1433 SQL Server", "2375 Docker API", "3306 MySQL", "3389 Remote Desktop", "5432 PostgreSQL",
                "5900 VNC", "5984 CouchDB", "6379 Redis", "9200 Elasticsearch", "11211 Memcached", "27017 MongoDB"};
        for (String x : r) RAWAN.put(Integer.parseInt(x.split(" ")[0]), x.substring(x.indexOf(' ') + 1));
    }

    public static InfoPort baca(String keluaran) {
        InfoPort h = new InfoPort();
        Map<String, List<String>> bagian = new HashMap<>();
        List<String> kini = new ArrayList<>();
        for (String b : keluaran.split("\n")) {
            if (b.startsWith("@@")) bagian.put(b.trim().substring(2), kini = new ArrayList<>());
            else if (!b.trim().isEmpty()) kini.add(b);
        }
        h.tanpaSs = bagian.containsKey("tidakada");

        Map<String, String> grup = pasangan(bagian.get("cgroup")), pm2 = pasangan(bagian.get("pm2"));
        List<String[]> docker = new ArrayList<>();
        for (String b : isi(bagian, "docker")) {
            String[] k = b.split("\t", -1);
            if (k.length == 3) docker.add(k);
        }
        TreeMap<String, Port> semua = new TreeMap<>();
        for (String b : isi(bagian, "port")) bacaPort(b, semua, grup, pm2, docker);
        h.port.addAll(semua.values());

        for (String b : isi(bagian, "domain")) {
            int i = b.indexOf('|');
            if (i > 0) h.domain.add(bacaDomain(b.substring(0, i), b.substring(i + 1)));
        }
        h.domain.sort((x, y) -> x.nama.compareTo(y.nama));
        return h;
    }

    private static List<String> isi(Map<String, List<String>> m, String nama) {
        List<String> l = m.get(nama);
        return l == null ? new ArrayList<>() : l;
    }

    /** Baris "kunci nilai" menjadi peta. */
    private static Map<String, String> pasangan(List<String> l) {
        Map<String, String> m = new HashMap<>();
        if (l != null) for (String b : l) {
            int i = b.indexOf(' ');
            if (i > 0) m.put(b.substring(0, i), b.substring(i + 1).trim());
        }
        return m;
    }

    private static void bacaPort(String b, Map<String, Port> semua, Map<String, String> grup, Map<String, String> pm2,
                                 List<String[]> docker) {
        String[] k = b.trim().split("\\s+");
        if (k.length < 6 || !k[0].equals("tcp") && !k[0].equals("udp")) return;
        int titik = k[4].lastIndexOf(':');
        int nomor;
        try {
            nomor = Integer.parseInt(k[4].substring(titik + 1));
        } catch (NumberFormatException e) {
            return;
        }
        boolean udp = k[0].equals("udp");
        String kunci = String.format(Locale.ROOT, "%05d%s", nomor, k[0]);
        Port p = semua.get(kunci);
        if (p == null) {
            semua.put(kunci, p = new Port());
            p.nomor = nomor;
            p.udp = udp;
            String rawan = RAWAN.get(nomor);
            p.umum = rawan != null ? rawan : UMUM.containsKey(nomor) ? UMUM.get(nomor) : "";
        }
        Akses a = akses(k[4].substring(0, Math.max(titik, 0)));
        if (a.compareTo(p.akses) > 0) p.akses = a;
        p.rawan = !udp && RAWAN.containsKey(nomor) && p.akses.compareTo(Akses.RUMAH) >= 0;
        if (p.program.isEmpty()) kenali(p, b, grup, pm2, docker);
    }

    static Akses akses(String alamat) {
        String a = alamat.replaceAll("[\\[\\]]|%.*", "").toLowerCase(Locale.ROOT);
        if (a.startsWith("::ffff:")) a = a.substring(7);
        if (a.startsWith("127.") || a.equals("::1")) return Akses.DALAM;
        // jembatan bawaan Docker dan mesin virtual, tidak terlihat dari perangkat lain
        if (a.matches("172\\.(1[7-9]|2\\d|3[01])\\..*") || a.startsWith("192.168.122.")) return Akses.DALAM;
        if (a.matches("100\\.(6[4-9]|[7-9]\\d|1[01]\\d|12[0-7])\\..*") || a.startsWith("fd7a:115c:a1e0:")) return Akses.TAILSCALE;
        if (a.startsWith("192.168.") || a.startsWith("10.") || a.startsWith("172.16.") || a.startsWith("169.254.")
                || a.matches("(fe80|f[cd][0-9a-f]{2}):.*")) return Akses.RUMAH;
        return Akses.SEMUA;
    }

    /** Dari yang paling jelas bagi pengguna: app PM2, container Docker, service, lalu nama proses. */
    private static void kenali(Port p, String b, Map<String, String> grup, Map<String, String> pm2, List<String[]> docker) {
        Matcher m = PROSES.matcher(b);
        String proses = "", pid = "";
        if (m.find()) {
            proses = m.group(1);
            pid = m.group(2);
        }
        if (pm2.containsKey(pid)) {
            p.program = pm2.get(pid).replaceAll("-\\d+$", "");
            p.asal = "PM2";
            return;
        }
        Matcher c = CGROUP.matcher(b);
        String jalur = "";
        if (c.find()) {
            jalur = c.group(1);
            if (jalur.startsWith("unreachable:")) {
                try {
                    jalur = grup.get(String.valueOf(Long.parseLong(jalur.substring(12), 16)));
                } catch (NumberFormatException e) {
                    jalur = null;
                }
                if (jalur == null) jalur = "";
            }
        }
        Matcher sc = SCOPE_DOCKER.matcher(jalur);
        String idContainer = sc.find() ? sc.group(1) : null;
        String service = service(jalur);
        for (String[] d : docker) {
            boolean cocok = d[0].equals(idContainer);
            // port container diteruskan oleh Docker sendiri, jadi jangan salah mengklaim port milik service lain
            if (!cocok && (service.isEmpty() || service.equals("docker"))) cocok = meneruskan(d[2], p.nomor, p.udp);
            if (!cocok) continue;
            p.program = d[1];
            p.asal = "Docker";
            return;
        }
        if (service.equals("docker") || idContainer != null) p.program = "Docker";
        else if (service.startsWith("pm2-") || proses.startsWith("PM2 ")) p.program = "PM2";
        else if (!service.isEmpty()) p.program = service;
        // Node.js menamai prosesnya MainThread, atau "node" disusul nama filenya
        else p.program = proses.equals("MainThread") || proses.startsWith("node ") ? "node" : proses;
    }

    private static boolean meneruskan(String port, int nomor, boolean udp) {
        Matcher m = PORT_DOCKER.matcher(port);
        while (m.find()) {
            int awal = Integer.parseInt(m.group(1)), akhir = m.group(2) == null ? awal : Integer.parseInt(m.group(2));
            if (nomor >= awal && nomor <= akhir && m.group(3).equals(udp ? "udp" : "tcp")) return true;
        }
        return false;
    }

    /** "system.slice/postgresql@16-main.service" menjadi "postgresql". Kosong kalau dijalankan dari sesi biasa. */
    private static String service(String jalur) {
        String nama = "";
        for (String x : jalur.split("/")) {
            if (x.endsWith(".service") && !x.startsWith("user@") && !x.startsWith("app-")) nama = x;
        }
        return nama.replaceAll("(@.*)?\\.service$", "");
    }

    private static Domain bacaDomain(String nama, String x509) {
        Domain d = new Domain();
        d.nama = nama;
        if (x509.trim().equals("?")) d.ssl = Domain.Ssl.TIDAK_TERBACA;
        int i = x509.indexOf("notAfter=");
        // server tanpa SSL untuk domain ini sering menjawab dengan sertifikat domain lain
        if (i < 0 || !x509.contains(" does match certificate")) return d;
        try {
            d.habis = new SimpleDateFormat("MMM d HH:mm:ss yyyy z", Locale.US)
                    .parse(x509.substring(i + 9).trim().replaceAll("\\s+", " ")).getTime();
            d.ssl = Domain.Ssl.ADA;
        } catch (ParseException e) {
            d.ssl = Domain.Ssl.TIDAK_TERBACA;
        }
        return d;
    }
}
