package id.failover.pantau;

import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import id.failover.pantau.core.Status;

/** Satu mini PC di Beranda. */
class KartuPc extends LinearLayout {
    private final Pantauan t;
    private final TextView keadaan, internet, masalah;
    private final View titik;
    private final LinearLayout ubin;
    private final Ubin cpu, ram, disk, suhu;

    KartuPc(Context c, Pantauan t) {
        super(c);
        this.t = t;
        setOrientation(VERTICAL);
        Ui.kartu(this, 18);
        setPadding(Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 12));
        Ui.klik(this, v -> c.startActivity(new Intent(c, DetailActivity.class).putExtra("id", t.p.id)));

        LinearLayout atas = Ui.baris(c);
        atas.addView(Ui.ikon(c, R.drawable.mini_pc, 0), Ui.ukuran(c, 92, 50, 2));
        LinearLayout tengah = Ui.kolom(c);
        tengah.addView(Ui.judul(c, t.p.nama, 19));
        LinearLayout k = Ui.baris(c);
        titik = new View(c);
        k.addView(titik, Ui.ukuran(c, 10, 10, 0));
        keadaan = Ui.teks(c, "", 15, R.color.redup);
        keadaan.setTypeface(Ui.tebal());
        k.addView(keadaan, Ui.ukuran(c, Ui.PAS, Ui.PAS, 7));
        internet = Ui.teks(c, "", 13, R.color.redup);
        internet.setMaxLines(1);
        internet.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tengah.addView(k, Ui.lebar(c, 3));
        // layar sempit atau huruf besar: pil internet turun ke baris sendiri supaya tidak terpotong
        android.content.res.Configuration f = getResources().getConfiguration();
        if (f.screenWidthDp / f.fontScale < 340) {
            LayoutParams pi = new LayoutParams(Ui.PAS, Ui.PAS);
            pi.topMargin = Ui.dp(c, 6);
            tengah.addView(internet, pi);
        } else {
            k.addView(internet, Ui.ukuran(c, Ui.PAS, Ui.PAS, 10));
        }
        atas.addView(tengah, Ui.bagi(c, 16));
        atas.addView(Ui.ikon(c, R.drawable.ic_kanan, R.color.redup), Ui.ukuran(c, 24, 24, 4));
        addView(atas);

        masalah = Ui.teks(c, "", 14, R.color.merah_tua);
        LinearLayout.LayoutParams pm = Ui.lebar(c, 10);
        pm.leftMargin = pm.rightMargin = Ui.dp(c, 4);
        addView(masalah, pm);

        ubin = new LinearLayout(c);
        cpu = new Ubin(c, "CPU", R.drawable.ic_cpu, R.color.biru);
        ram = new Ubin(c, "RAM", R.drawable.ic_ram, R.color.hijau);
        disk = new Ubin(c, "Disk", R.drawable.ic_disk, R.color.ungu);
        suhu = new Ubin(c, "Suhu", R.drawable.ic_suhu, 0);
        ubin.addView(cpu, sama(c, 0));
        ubin.addView(ram, sama(c, 8));
        ubin.addView(disk, sama(c, 8));
        ubin.addView(suhu, sama(c, 8));
        addView(ubin, Ui.lebar(c, 14));
        segarkan();
    }

    private static LayoutParams sama(Context c, float kiri) {
        LayoutParams p = Ui.bagi(c, kiri);
        p.height = Ui.PENUH;
        return p;
    }

    void segarkan() {
        warnaiKeadaan(t, titik, keadaan);
        String n = t.internet();
        // alamat IP sudah ada di kartu Internet, di sini cuma bikin sesak
        internet.setVisibility(n.isEmpty() || t.internetTanpaNama() ? GONE : VISIBLE);
        warnaiInternet(t, internet);
        String m = t.masalah();
        masalah.setText(m);
        masalah.setTextColor(getContext().getColor(warnaMasalah(t)));
        masalah.setVisibility(m.isEmpty() ? GONE : VISIBLE);
        Status s = t.status;
        // angka lama tidak berguna saat mini PC tidak terjangkau
        boolean ada = s != null && t.keadaan != Pantauan.Keadaan.OFFLINE;
        ubin.setVisibility(ada ? VISIBLE : GONE);
        if (!ada) return;
        cpu.isi(s.cpu, "%", 90);
        ram.isi(s.ram, "%", 90);
        disk.isi(s.disk, "%", 90);
        suhu.isi(s.suhu, "°C", 85);
    }

    static void warnaiKeadaan(Pantauan t, View titik, TextView teks) {
        Context c = teks.getContext();
        boolean on = t.keadaan == Pantauan.Keadaan.ONLINE, off = t.keadaan == Pantauan.Keadaan.OFFLINE;
        titik.setBackground(Ui.kotak(c, on ? R.color.hijau : off ? R.color.merah : R.color.redup, 6));
        teks.setText(t.namaKeadaan());
        teks.setTextColor(c.getColor(on ? R.color.hijau_tua : off ? R.color.merah_tua : R.color.redup));
    }

    static int warnaMasalah(Pantauan t) {
        return t.keadaan == Pantauan.Keadaan.OFFLINE ? R.color.merah_tua : R.color.oranye_tua;
    }

    static void warnaiInternet(Pantauan t, TextView v) {
        boolean cad = t.pakaiCadangan();
        Ui.pil(v, t.internet(), cad ? R.color.oranye_muda : R.color.biru_muda, cad ? R.color.oranye_tua : R.color.tinta);
    }

    /** Ikon, angka, dan batang kecil. */
    private static class Ubin extends LinearLayout {
        private final TextView angka;
        private final View batang, sisa;
        private final String nama;
        private final int warna;

        /** @param warna 0 berarti tanpa batang */
        Ubin(Context c, String nama, int ikon, int warna) {
            super(c);
            this.nama = nama;
            this.warna = warna;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            android.graphics.drawable.GradientDrawable g = Ui.kotak(c, R.color.ubin, 12);
            g.setStroke(Ui.dp(c, 1), c.getColor(R.color.garis));
            setBackground(g);
            setPadding(Ui.dp(c, 9), Ui.dp(c, 11), Ui.dp(c, 9), Ui.dp(c, 11));
            ImageView i = Ui.ikon(c, ikon, warna == 0 ? R.color.merah : R.color.tinta);
            addView(i, new LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));
            angka = Ui.judul(c, "–", 16);
            angka.setGravity(Gravity.CENTER);
            angka.setMaxLines(1);
            addView(angka, Ui.lebar(c, 4));
            LinearLayout b = new LinearLayout(c);
            b.setBackground(Ui.kotak(c, R.color.garis, 4));
            b.setClipToOutline(true);
            batang = new View(c);
            sisa = new View(c);
            b.addView(batang, new LayoutParams(0, Ui.PENUH, 0));
            b.addView(sisa, new LayoutParams(0, Ui.PENUH, 100));
            LayoutParams p = Ui.lebar(c, 6);
            p.height = Ui.dp(c, 7);
            addView(b, p);
            if (warna == 0) b.setVisibility(INVISIBLE);
        }

        void isi(int n, String satuan, int batas) {
            Context c = getContext();
            boolean gawat = n >= batas;
            angka.setText(n < 0 ? "–" : n + satuan);
            angka.setTextColor(c.getColor(gawat ? R.color.merah_tua : R.color.tinta));
            batang.setBackground(Ui.kotak(c, gawat ? R.color.merah : warna == 0 ? R.color.merah : warna, 4));
            int x = Math.max(0, Math.min(100, n));
            ((LayoutParams) batang.getLayoutParams()).weight = x;
            ((LayoutParams) sisa.getLayoutParams()).weight = 100 - x;
            batang.requestLayout();
            setContentDescription(nama + " " + (n < 0 ? "tidak diketahui" : n + satuan));
        }
    }
}
