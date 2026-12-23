package id.failover.pantau;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;

import id.failover.pantau.core.Layanan;
import id.failover.pantau.core.Perintah;
import id.failover.pantau.core.Ssh;

/** Daftar container Docker atau app PM2. Dimuat saat dibuka saja, karena perintahnya lebih berat dari cek biasa. */
class LayananView extends LinearLayout {
    static final String DOCKER = "Docker", PM2 = "PM2";

    private final Activity a;
    private final String id, user, mode;

    interface Tugas<T> {
        T kerjakan(Ssh s) throws IOException;
    }

    interface Hasil<T> {
        void terima(T t);
    }

    LayananView(Activity a, Pantauan t, String mode) {
        super(a);
        this.a = a;
        this.id = t.p.id;
        this.user = t.p.user;
        this.mode = mode;
        setOrientation(VERTICAL);
    }

    private <T> void jalankan(Tugas<T> t, Hasil<T> h) {
        jalankan(a, id, t, h, e -> kabar("Tidak bisa tersambung", String.valueOf(e.getMessage())));
    }

    /** Menjalankan perintah SSH di latar, lalu menyerahkan hasilnya ke layar kalau layarnya masih ada. */
    static <T> void jalankan(Activity a, String id, Tugas<T> t, Hasil<T> h, Hasil<IOException> gagal) {
        App app = App.dari(a);
        app.latar(() -> {
            try {
                id.failover.pantau.core.Perangkat p = app.cari(id);
                if (p == null) return;
                T hasil = t.kerjakan(app.ssh(p));
                a.runOnUiThread(() -> {
                    if (!a.isDestroyed()) h.terima(hasil);
                });
            } catch (IOException e) {
                a.runOnUiThread(() -> {
                    if (!a.isDestroyed()) gagal.terima(e);
                });
            }
        });
    }

    private boolean docker() {
        return mode.equals(DOCKER);
    }

    void muat() {
        kabar(null, "Memuat…");
        if (docker()) jalankan(s -> Layanan.bacaDocker(s.jalankan(Perintah.docker(), 20000)), this::tampil);
        else jalankan(s -> Layanan.bacaPm2(s.jalankan(Perintah.pm2(), 20000)), this::tampil);
    }

    private void kabar(String judul, String teks, String perintah) {
        kabar(judul, teks);
        addView(Ui.perintah(a, perintah), Ui.lebar(a, 12));
    }

    private void kabar(String judul, String teks) {
        removeAllViews();
        if (judul != null) addView(Ui.judul(a, judul, 16));
        TextView t = Ui.teks(a, teks, 14, R.color.redup);
        t.setTextIsSelectable(judul != null);
        addView(t, Ui.lebar(a, judul == null ? 0 : 4));
    }

    void tampil(Layanan.Daftar d) {
        switch (d.masalah) {
            case BELUM_TERPASANG:
                kabar(mode + " belum terpasang", "Tidak ada " + mode + " di mini PC ini"
                        + (docker() ? "." : " untuk user " + user + "."));
                return;
            case TIDAK_JALAN:
                if (docker()) kabar("Docker tidak jalan", "Nyalakan di mini PC:", "sudo systemctl start docker");
                else kabar("PM2 tidak jalan", "Belum ada app yang dijalankan user " + user + ".");
                return;
            case DITOLAK:
                kabar("Belum boleh mengatur Docker", "Jalankan di mini PC. Akses ini setara root, jadi untuk user kamu sendiri saja.",
                        "sudo usermod -aG docker " + user);
                return;
            case LAIN:
                kabar("Ada masalah di " + mode, d.pesan);
                return;
            default:
                break;
        }
        if (d.isi.isEmpty()) {
            kabar("Masih kosong", docker() ? "Belum ada container di mini PC ini." : "Belum ada app PM2 di mini PC ini.");
            return;
        }
        removeAllViews();
        for (Layanan l : d.isi) {
            if (getChildCount() > 0) {
                View g = Ui.garis(a);
                LayoutParams p = (LayoutParams) g.getLayoutParams();
                p.topMargin = p.bottomMargin = Ui.dp(a, 14);
                addView(g);
            }
            LinearLayout atas = Ui.baris(a);
            atas.addView(Ui.judul(a, l.nama, 16), Ui.bagi(a, 0));
            TextView s = Ui.teks(a, "", 13, R.color.tinta);
            if (l.bermasalah) Ui.pil(s, "Bermasalah", R.color.oranye_muda, R.color.oranye_tua);
            else Ui.pil(s, l.jalan ? "Jalan" : "Mati", l.jalan ? R.color.hijau_muda : R.color.merah_muda,
                    l.jalan ? R.color.hijau_tua : R.color.merah_tua);
            atas.addView(s, Ui.ukuran(a, Ui.PAS, Ui.PAS, 8));
            addView(atas);
            addView(Ui.teks(a, l.keterangan, 14, R.color.redup), Ui.lebar(a, 3));
            LinearLayout tombol = new LinearLayout(a);
            String aksi = l.jalan ? "Restart" : "Nyalakan";
            tombol.addView(Ui.tombol(a, aksi, false, v -> tanya(l, aksi)), Ui.bagi(a, 0));
            tombol.addView(Ui.tombol(a, "Log", false, v -> log(l)), Ui.bagi(a, 10));
            addView(tombol, Ui.lebar(a, 10));
        }
    }

    private void tanya(Layanan l, String aksi) {
        new AlertDialog.Builder(a)
                .setTitle(aksi + " " + l.nama + "?")
                .setMessage(l.jalan ? "Layanannya berhenti sebentar, lalu jalan lagi." : "Layanan ini akan dijalankan.")
                .setPositiveButton(aksi, (d, w) -> {
                    kabar(null, aksi + " " + l.nama + "…");
                    jalankan(s -> s.jalankan(docker() ? Perintah.dockerRestart(l.nama) : Perintah.pm2Restart(l.id), 90000), h -> {
                        if (h.kode == 0) {
                            Toast.makeText(a, l.nama + " sudah jalan lagi", Toast.LENGTH_SHORT).show();
                            muat();
                        } else {
                            kabar(aksi + " " + l.nama + " gagal", h.keluaran.trim());
                        }
                    });
                })
                .setNegativeButton("Batal", null).show();
    }

    private void log(Layanan l) {
        jalankan(s -> s.jalankan(docker() ? Perintah.dockerLog(l.nama) : Perintah.pm2Log(l.id), 20000), h -> {
            String o = bersih(h.keluaran).replaceAll("(?m)^\\[TAILING].*\n?", "").trim();
            TextView t = Ui.teks(a, o.isEmpty() ? "Log masih kosong." : o, 12, R.color.tinta);
            t.setTypeface(Typeface.MONOSPACE);
            t.setTextIsSelectable(true);
            int x = Ui.dp(a, 20);
            t.setPadding(x, Ui.dp(a, 8), x, 0);
            ScrollView g = new ScrollView(a);
            g.addView(t);
            new AlertDialog.Builder(a).setTitle("Log " + l.nama).setView(g).setPositiveButton("Tutup", null).show();
            g.post(() -> g.fullScroll(View.FOCUS_DOWN));
        });
    }

    /** Membuang kode warna terminal. */
    static String bersih(String s) {
        return s.replaceAll("\u001B\\[[0-9;?]*[A-Za-z]", "").replace("\r", "");
    }
}
