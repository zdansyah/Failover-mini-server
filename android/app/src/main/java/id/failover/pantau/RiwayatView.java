package id.failover.pantau;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.List;

import id.failover.pantau.core.Status;
import id.failover.pantau.core.Status.Kejadian.Jenis;

/** Riwayat pindah internet satu mini PC, dikelompokkan per hari. */
class RiwayatView extends LinearLayout {
    private String terpasang = "";

    RiwayatView(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setClipToPadding(false);
        setClipChildren(false);
    }

    void segarkan(Pantauan t) {
        Status s = t.status;
        List<Status.Kejadian> r = s == null ? null : s.riwayat;
        // susun ulang hanya kalau isinya berubah, supaya posisi gulir tidak lompat
        String tanda = t.p.id + (r == null || r.isEmpty() ? "-" + t.keadaan + (s != null && s.failoverTerpasang)
                : r.size() + "/" + r.get(0).detik + Ui.hari(r.get(0).detik));
        if (tanda.equals(terpasang)) return;
        terpasang = tanda;
        removeAllViews();
        if (r == null || r.isEmpty()) {
            kosong(t);
            return;
        }
        LinearLayout kartu = null;
        String hari = "";
        for (int i = 0; i < r.size(); i++) {
            String h = Ui.hari(r.get(i).detik);
            boolean awal = !h.equals(hari);
            boolean akhir = i + 1 == r.size() || !Ui.hari(r.get(i + 1).detik).equals(h);
            if (awal) {
                kartu = Ui.panel(getContext());
                kartu.addView(Ui.teks(getContext(), h, 15, R.color.redup));
                kartu.addView(Ui.garis(getContext()), jarak(10));
                addView(kartu, Ui.lebar(getContext(), hari.isEmpty() ? 0 : 14));
                hari = h;
            }
            kartu.addView(new Baris(getContext(), r, i, awal, akhir));
        }
    }

    private LayoutParams jarak(float atas) {
        LayoutParams p = new LayoutParams(Ui.PENUH, Math.max(1, Ui.dp(getContext(), 1)));
        p.topMargin = Ui.dp(getContext(), atas);
        return p;
    }

    private void kosong(Pantauan t) {
        Context c = getContext();
        LinearLayout k = Ui.panel(c);
        Status s = t.status;
        String judul, isi, perintah = null;
        if (s == null) {
            judul = t.keadaan == Pantauan.Keadaan.OFFLINE ? t.namaKeadaan() : "Memuat…";
            isi = t.masalah();
        } else if (s.riwayatDitolak) {
            judul = "Belum boleh membaca log";
            isi = "Jalankan di mini PC, nanti riwayatnya muncul sendiri.";
            perintah = "sudo usermod -aG adm " + t.p.user;
        } else {
            judul = "Belum ada riwayat";
            isi = s.failoverTerpasang ? "Internet belum pernah pindah." : "Failover belum dipasang di mini PC ini.";
        }
        k.addView(Ui.judul(c, judul, 17));
        if (!isi.isEmpty()) {
            android.widget.TextView x = Ui.teks(c, isi, 15, R.color.redup);
            x.setTextIsSelectable(true);
            k.addView(x, Ui.lebar(c, 6));
        }
        if (perintah != null) k.addView(Ui.perintah(c, perintah), Ui.lebar(c, 12));
        addView(k);
    }

    /** Satu kejadian, dengan garis waktu di kiri. */
    private static class Baris extends LinearLayout {
        private final Paint cat = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean awal, akhir;

        Baris(Context c, List<Status.Kejadian> r, int i, boolean awal, boolean akhir) {
            super(c);
            this.awal = awal;
            this.akhir = akhir;
            setWillNotDraw(false);
            setPadding(Ui.dp(c, 28), Ui.dp(c, 14), 0, akhir ? 0 : Ui.dp(c, 14));
            Status.Kejadian e = r.get(i);
            String judul, ket;
            int ikon, latar, warna;
            if (e.jenis == Jenis.PINDAH) {
                judul = "Pindah ke " + sesudah(e.pesan, "pindah ke ");
                ket = "MyRepublic tidak terjangkau";
                ikon = R.drawable.ic_pindah;
                latar = R.color.biru_muda;
                warna = R.color.biru;
            } else if (e.jenis == Jenis.BALIK) {
                judul = "Kembali ke MyRepublic";
                long mulai = pindahSebelum(r, i);
                ket = mulai > 0 ? "Cadangan dipakai " + Ui.lama(e.detik - mulai) : "Koneksi normal";
                ikon = R.drawable.ic_wifi;
                latar = R.color.hijau_muda;
                warna = R.color.hijau;
            } else if (e.jenis == Jenis.MULAI) {
                judul = "Failover mulai berjalan";
                ket = "Service dinyalakan";
                ikon = R.drawable.ic_mulai;
                latar = R.color.ubin;
                warna = R.color.redup;
            } else {
                judul = "Ada masalah";
                ket = e.pesan.replace("PERINGATAN: internet", "Internet");
                ikon = R.drawable.ic_peringatan;
                latar = R.color.merah_muda;
                warna = R.color.merah;
            }
            ImageView g = Ui.ikon(c, ikon, warna);
            g.setBackground(Ui.kotak(c, latar, 14));
            int x = Ui.dp(c, 13);
            g.setPadding(x, x, x, x);
            addView(g, Ui.ukuran(c, 52, 52, 0));
            LinearLayout t = Ui.kolom(c);
            t.addView(Ui.teks(c, Ui.jam(e.detik), 14, R.color.redup));
            t.addView(Ui.judul(c, judul, 16));
            t.addView(Ui.teks(c, ket, 14, R.color.redup), Ui.lebar(c, 1));
            addView(t, Ui.bagi(c, 14));
        }

        @Override
        protected void onDraw(Canvas k) {
            float d = getResources().getDisplayMetrics().density, x = 8 * d;
            float y = getPaddingTop() + 26 * d;
            cat.setColor(getContext().getColor(R.color.garis));
            cat.setStrokeWidth(2 * d);
            if (!awal) k.drawLine(x, 0, x, y, cat);
            if (!akhir) {
                k.drawLine(x, y, x, getHeight(), cat);
                cat.setStrokeWidth(d);
                k.drawLine(getPaddingLeft(), getHeight() - d / 2, getWidth(), getHeight() - d / 2, cat);
            }
            cat.setColor(getContext().getColor(R.color.redup));
            k.drawCircle(x, y, 5 * d, cat);
        }

        private static String sesudah(String s, String kata) {
            int i = s.indexOf(kata);
            return i < 0 ? s : s.substring(i + kata.length());
        }

        private static long pindahSebelum(List<Status.Kejadian> r, int i) {
            for (int j = i + 1; j < r.size(); j++) {
                if (r.get(j).jenis == Jenis.PINDAH) return r.get(j).detik;
                if (r.get(j).jenis == Jenis.BALIK) return 0;
            }
            return 0;
        }
    }
}
