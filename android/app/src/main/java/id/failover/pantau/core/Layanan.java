package id.failover.pantau.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Satu container Docker atau satu app PM2. */
public class Layanan {
    public enum Masalah { TIDAK_ADA, BELUM_TERPASANG, TIDAK_JALAN, DITOLAK, LAIN }

    public static class Daftar {
        public final List<Layanan> isi = new ArrayList<>();
        public Masalah masalah = Masalah.TIDAK_ADA;
        public String pesan = "";
    }

    public String nama = "";
    /** Nomor app PM2, -1 untuk Docker. */
    public int id = -1;
    public boolean jalan;
    /** Jalan, tapi healthcheck-nya gagal atau terus-menerus restart. */
    public boolean bermasalah;
    public String keterangan = "";

    public static Daftar bacaDocker(Ssh.Hasil h) {
        Daftar d = new Daftar();
        String o = h.keluaran.trim();
        if (o.equals("@@tidakada")) {
            d.masalah = Masalah.BELUM_TERPASANG;
            return d;
        }
        if (h.kode != 0) {
            d.masalah = o.contains("permission denied") ? Masalah.DITOLAK
                    : o.contains("Is the docker daemon running") || o.contains("failed to connect")
                    ? Masalah.TIDAK_JALAN : Masalah.LAIN;
            d.pesan = o;
            return d;
        }
        for (String b : o.split("\n")) {
            String[] k = b.split("\t");
            if (k.length < 4) continue;
            Layanan l = new Layanan();
            l.nama = k[0];
            l.jalan = k[1].equals("running") || k[1].equals("restarting");
            l.bermasalah = k[1].equals("restarting") || k[2].contains("(unhealthy)");
            l.keterangan = k[3] + "\n" + k[2];
            d.isi.add(l);
        }
        return d;
    }

    public static Daftar bacaPm2(Ssh.Hasil h) {
        Daftar d = new Daftar();
        String o = h.keluaran.trim();
        if (o.equals("@@tidakada")) {
            d.masalah = Masalah.BELUM_TERPASANG;
            return d;
        }
        if (o.equals("@@mati")) {
            d.masalah = Masalah.TIDAK_JALAN;
            return d;
        }
        // pm2 kadang mencetak peringatan versi sebelum JSON-nya
        String json = null;
        for (String b : o.split("\n")) if (b.startsWith("[{") || b.trim().equals("[]")) json = b;
        try {
            if (json == null) throw new JSONException("tidak ada JSON");
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.getJSONObject(i);
                JSONObject env = x.getJSONObject("pm2_env");
                JSONObject monit = x.optJSONObject("monit");
                Layanan l = new Layanan();
                l.nama = x.getString("name");
                l.id = x.getInt("pm_id");
                String st = env.optString("status");
                l.jalan = st.equals("online");
                long mem = monit == null ? 0 : monit.optLong("memory") / (1024 * 1024);
                l.keterangan = (l.jalan ? "RAM " + mem + " MB" : "Status: " + st)
                        + "\nSudah restart " + env.optInt("restart_time") + " kali";
                d.isi.add(l);
            }
        } catch (JSONException e) {
            d.masalah = Masalah.LAIN;
            d.pesan = o;
        }
        return d;
    }
}
