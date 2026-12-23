package id.failover.pantau;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import id.failover.pantau.core.SshGagal;
import id.failover.pantau.core.Status;

/** Layar utama dengan empat halaman: Beranda, Perangkat, Riwayat, Pengaturan. */
public class MainActivity extends Layar {
    private static final String[] NAMA = {"Beranda", "Perangkat", "Riwayat", "Pengaturan"};
    private static final int[] IKON = {R.drawable.ic_beranda, R.drawable.ic_perangkat, R.drawable.ic_riwayat,
            R.drawable.ic_pengaturan};
    static final int BERANDA = 0, PERANGKAT = 1, RIWAYAT = 2, PENGATURAN = 3;

    private Runnable perbarui = () -> { };
    private final Runnable segarkan = () -> perbarui.run();
    private FrameLayout wadah;
    private LinearLayout menu;
    private int halaman;
    private String idRiwayat;
    private boolean heroTerbuka;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout akar = Ui.kolom(this);
        akar.setFitsSystemWindows(true);
        wadah = new FrameLayout(this);
        akar.addView(wadah, new LinearLayout.LayoutParams(Ui.PENUH, 0, 1));
        menu = new LinearLayout(this);
        GradientDrawable g = Ui.kotak(this, R.color.panel, 0);
        float x = Ui.dp(this, 20);
        g.setCornerRadii(new float[]{x, x, x, x, 0, 0, 0, 0});
        menu.setBackground(g);
        menu.setElevation(Ui.dp(this, 8));
        menu.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        for (int i = 0; i < NAMA.length; i++) {
            int ke = i;
            LinearLayout t = Ui.kolom(this);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
            t.addView(Ui.ikon(this, IKON[i], R.color.redup), new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
            TextView n = Ui.teks(this, NAMA[i], 12, R.color.redup);
            n.setMaxLines(1);
            n.setGravity(Gravity.CENTER);
            n.setAutoSizeTextTypeUniformWithConfiguration(8, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            t.addView(n, Ui.ukuran(this, Ui.PENUH, 18 * Math.min(1.2f, getResources().getConfiguration().fontScale), 0));
            menu.addView(Ui.klik(t, v -> buka(ke)), Ui.bagi(this, i == 0 ? 0 : 4));
        }
        akar.addView(menu);
        setContentView(akar);
        if (b != null) {
            halaman = b.getInt("halaman");
            idRiwayat = b.getString("idRiwayat");
        } else {
            halaman = getIntent().getIntExtra("halaman", BERANDA);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("halaman", halaman);
        b.putString("idRiwayat", idRiwayat);
    }

    @Override
    protected void onStart() {
        super.onStart();
        App.dari(this).dengar(segarkan);
        buka(halaman);
    }

    @Override
    protected void onStop() {
        App.dari(this).berhentiDengar(segarkan);
        super.onStop();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (halaman != BERANDA) buka(BERANDA);
        else super.onBackPressed();
    }

    void buka(int ke) {
        halaman = ke;
        for (int i = 0; i < NAMA.length; i++) {
            LinearLayout t = (LinearLayout) menu.getChildAt(i);
            int warna = i == ke ? R.color.biru : R.color.redup;
            t.setBackground(i == ke ? Ui.kotak(this, R.color.biru_muda, 14) : null);
            t.setSelected(i == ke);
            ((ImageView) t.getChildAt(0)).setImageTintList(ColorStateList.valueOf(getColor(warna)));
            ((TextView) t.getChildAt(1)).setTextColor(getColor(i == ke ? R.color.tinta : warna));
        }
        wadah.removeAllViews();
        LinearLayout akar = Ui.kolom(this);
        ScrollView s = new ScrollView(this);
        LinearLayout isi = Ui.gulir(this, s);
        View kanan = null;
        if (ke == BERANDA) kanan = beranda(isi);
        else if (ke == PERANGKAT) kanan = perangkat(isi);
        else if (ke == RIWAYAT) kanan = riwayat(isi);
        else pengaturan(isi);

        LinearLayout atas = Ui.baris(this);
        atas.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        atas.setMinimumHeight(Ui.dp(this, 72));
        if (ke == BERANDA) atas.addView(Ui.ikon(this, R.drawable.logo, 0), Ui.ukuran(this, 38, 38, 0));
        TextView judul = Ui.judul(this, ke == BERANDA ? getString(R.string.nama_aplikasi) : NAMA[ke], 22);
        if (android.os.Build.VERSION.SDK_INT >= 28) judul.setAccessibilityHeading(true);
        atas.addView(judul, Ui.bagi(this, ke == BERANDA ? 14 : 0));
        if (kanan != null) atas.addView(kanan);
        akar.addView(atas);
        akar.addView(s, new LinearLayout.LayoutParams(Ui.PENUH, 0, 1));
        wadah.addView(akar);
        perbarui.run();
    }

    // ---- Beranda ----

    private View beranda(LinearLayout isi) {
        List<Pantauan> semua = App.dari(this).pantauan();
        if (semua.isEmpty()) {
            perbarui = () -> {
                if (!App.dari(this).pantauan().isEmpty()) buka(BERANDA);
            };
            kosong(isi);
            return null;
        }
        LinearLayout hero = hero(isi);
        TextView label = hero.findViewWithTag("label"), namaInternet = hero.findViewWithTag("nama"), ket = hero.findViewWithTag("ket");
        LinearLayout rinci = hero.findViewWithTag("rinci");
        ImageView panah = hero.findViewWithTag("panah");

        LinearLayout tailscale = Ui.panel(this);
        tailscale.addView(Ui.judul(this, "Tailscale di HP belum nyala", 16));
        tailscale.addView(Ui.teks(this, "Dari luar rumah, mini PC cuma bisa dibuka kalau Tailscale nyala.", 14,
                R.color.redup), Ui.lebar(this, 2));
        tailscale.addView(Ui.tombol(this, "Buka Tailscale", true, v -> bukaTailscale()), Ui.lebar(this, 12));
        isi.addView(tailscale, Ui.lebar(this, 14));

        List<KartuPc> kartu = new ArrayList<>();
        for (Pantauan t : semua) {
            KartuPc k = new KartuPc(this, t);
            kartu.add(k);
            isi.addView(k, Ui.lebar(this, 14));
        }

        FrameLayout lonceng = new FrameLayout(this);
        lonceng.addView(Ui.tombolIkon(this, R.drawable.ic_lonceng, "Riwayat pindah internet", v -> buka(RIWAYAT)));
        View baru = new View(this);
        baru.setBackground(Ui.kotak(this, R.color.biru, 5));
        FrameLayout.LayoutParams pb = new FrameLayout.LayoutParams(Ui.dp(this, 9), Ui.dp(this, 9), Gravity.TOP | Gravity.END);
        pb.topMargin = pb.rightMargin = Ui.dp(this, 8);
        lonceng.addView(baru, pb);

        perbarui = () -> {
            if (App.dari(this).pantauan() != semua) {
                buka(BERANDA);
                return;
            }
            boolean offline = false, takTerjangkau = false;
            Set<String> nama = new LinkedHashSet<>();
            boolean cadangan = false, tanpaNama = false;
            for (Pantauan t : semua) {
                offline |= t.keadaan == Pantauan.Keadaan.OFFLINE;
                takTerjangkau |= t.keadaan == Pantauan.Keadaan.OFFLINE && t.galat instanceof SshGagal
                        && ((SshGagal) t.galat).sebab == SshGagal.Sebab.TIDAK_TERJANGKAU;
                cadangan |= t.pakaiCadangan();
                tanpaNama |= t.internetTanpaNama();
                if (!t.internet().isEmpty()) nama.add(t.internet());
            }
            boolean satuIp = tanpaNama && nama.size() == 1;
            label.setText(nama.isEmpty() ? "Internet" : "Internet aktif");
            namaInternet.setText(nama.isEmpty() ? offline ? "Tidak terhubung" : "Menyambung…"
                    : satuIp ? "Terhubung" : String.join(" & ", nama));
            namaInternet.setTextSize(nama.size() > 1 ? 18 : 23);
            ket.setText(cadangan ? "Kuota sedang jalan" : satuIp ? "Lewat " + nama.iterator().next() : "");
            ket.setVisibility(ket.length() > 0 ? View.VISIBLE : View.GONE);
            ((LatarHero) hero.getBackground()).nyala(!nama.isEmpty());
            // rincian per mini PC hanya berguna kalau mini PC-nya lebih dari satu
            boolean buka = heroTerbuka && semua.size() > 1;
            panah.setVisibility(semua.size() > 1 ? View.VISIBLE : View.GONE);
            panah.setRotation(buka ? 180 : 0);
            rinci.setVisibility(buka ? View.VISIBLE : View.GONE);
            rinci.removeAllViews();
            for (Pantauan t : semua) {
                LinearLayout b = Ui.baris(this);
                b.addView(Ui.teks(this, t.p.nama, 15, R.color.putih), Ui.bagi(this, 0));
                TextView n = Ui.teks(this, t.internet().isEmpty() ? t.namaKeadaan() : t.internet(), 15, R.color.putih);
                n.setTypeface(Ui.tebal());
                b.addView(n);
                rinci.addView(b, Ui.lebar(this, 8));
            }
            tailscale.setVisibility(takTerjangkau && !adaVpn() ? View.VISIBLE : View.GONE);
            baru.setVisibility(kejadianTerbaru() > App.dari(this).pref().getLong("dilihat", 0) ? View.VISIBLE : View.GONE);
            for (KartuPc k : kartu) k.segarkan();
        };
        return lonceng;
    }

    private LinearLayout hero(LinearLayout isi) {
        LinearLayout h = Ui.kolom(this);
        h.setBackground(new LatarHero(this));
        h.setElevation(Ui.dp(this, 4));
        h.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        LinearLayout b = Ui.baris(this);
        ImageView g = Ui.ikon(this, R.drawable.ic_bumi, R.color.putih);
        GradientDrawable bulat = new GradientDrawable();
        bulat.setShape(GradientDrawable.OVAL);
        bulat.setColor(0x44FFFFFF);
        g.setBackground(bulat);
        int x = Ui.dp(this, 13);
        g.setPadding(x, x, x, x);
        b.addView(g, Ui.ukuran(this, 54, 54, 0));
        LinearLayout t = Ui.kolom(this);
        TextView label = Ui.teks(this, "", 14, R.color.putih);
        label.setTag("label");
        t.addView(label);
        TextView nama = Ui.judul(this, "", 23);
        nama.setTextColor(getColor(R.color.putih));
        nama.setTag("nama");
        t.addView(nama);
        ImageView panah = Ui.ikon(this, R.drawable.ic_bawah, R.color.putih);
        panah.setTag("panah");
        TextView ket = Ui.teks(this, "", 14, R.color.putih);
        ket.setTag("ket");
        t.addView(ket);
        b.addView(t, Ui.bagi(this, 14));
        b.addView(panah, Ui.ukuran(this, 24, 24, 8));
        h.addView(b);
        LinearLayout rinci = Ui.kolom(this);
        rinci.setTag("rinci");
        h.addView(rinci, Ui.lebar(this, 8));
        if (App.dari(this).pantauan().size() > 1) {
            Ui.klik(h, v -> {
                heroTerbuka = !heroTerbuka;
                perbarui.run();
            });
        }
        isi.addView(h, Ui.lebar(this, 0));
        return h;
    }

    private void kosong(LinearLayout isi) {
        LinearLayout p = Ui.panel(this);
        p.addView(Ui.ikon(this, R.drawable.mini_pc, 0), Ui.ukuran(this, Ui.PENUH, 100, 0));
        TextView j = Ui.judul(this, "Belum ada mini PC", 19);
        j.setGravity(Gravity.CENTER);
        p.addView(j, Ui.lebar(this, 14));
        TextView t = Ui.teks(this, "Siapkan IP Tailscale mini PC (depannya 100.), username, dan password Ubuntu-nya.", 15,
                R.color.redup);
        t.setGravity(Gravity.CENTER);
        p.addView(t, Ui.lebar(this, 6));
        p.addView(Ui.tombol(this, "Tambah mini PC", true, v -> tambah()), Ui.lebar(this, 18));
        isi.addView(p);
    }

    private long kejadianTerbaru() {
        long x = 0;
        for (Pantauan t : App.dari(this).pantauan()) {
            if (t.status == null || t.status.riwayat == null) continue;
            for (Status.Kejadian k : t.status.riwayat) {
                if (k.jenis != Status.Kejadian.Jenis.MULAI) x = Math.max(x, k.detik);
            }
        }
        return x;
    }

    private void tambah() {
        startActivity(new Intent(this, UbahActivity.class));
    }

    @SuppressWarnings("deprecation")
    private boolean adaVpn() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        for (Network n : cm.getAllNetworks()) {
            NetworkCapabilities c = cm.getNetworkCapabilities(n);
            if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true;
        }
        return false;
    }

    private void bukaTailscale() {
        Intent i = getPackageManager().getLaunchIntentForPackage("com.tailscale.ipn");
        if (i != null) startActivity(i);
        else new AlertDialog.Builder(this).setMessage("Tailscale belum terpasang di HP ini. Pasang dulu dari Play Store.")
                .setPositiveButton("Tutup", null).show();
    }

    // ---- Perangkat ----

    private View perangkat(LinearLayout isi) {
        List<Pantauan> semua = App.dari(this).pantauan();
        if (semua.isEmpty()) kosong(isi);
        List<Runnable> tugas = new ArrayList<>();
        for (Pantauan t : semua) {
            LinearLayout k = Ui.panel(this);
            LinearLayout atas = Ui.baris(this);
            atas.addView(Ui.ikon(this, R.drawable.mini_pc, 0), Ui.ukuran(this, 72, 40, 0));
            LinearLayout n = Ui.kolom(this);
            n.addView(Ui.judul(this, t.p.nama, 18));
            LinearLayout b = Ui.baris(this);
            View titik = new View(this);
            b.addView(titik, Ui.ukuran(this, 10, 10, 0));
            TextView keadaan = Ui.teks(this, "", 14, R.color.redup);
            b.addView(keadaan, Ui.ukuran(this, Ui.PAS, Ui.PAS, 7));
            n.addView(b, Ui.lebar(this, 2));
            atas.addView(n, Ui.bagi(this, 14));
            atas.addView(Ui.tombol(this, "Ubah", false, v ->
                    startActivity(new Intent(this, UbahActivity.class).putExtra("id", t.p.id))));
            k.addView(atas);
            k.addView(Ui.garis(this), garisAtas(14));
            rincian(k, "IP Tailscale", t.p.alamat);
            if (!t.p.lokal.isEmpty()) rincian(k, "IP di rumah", t.p.lokal);
            rincian(k, "Username", t.p.user);
            isi.addView(k, Ui.lebar(this, isi.getChildCount() == 0 ? 0 : 14));
            tugas.add(() -> KartuPc.warnaiKeadaan(t, titik, keadaan));
        }
        perbarui = () -> {
            if (App.dari(this).pantauan() != semua) buka(PERANGKAT);
            else for (Runnable r : tugas) r.run();
        };
        return Ui.tombolIkon(this, R.drawable.ic_tambah, "Tambah mini PC", v -> tambah());
    }

    private LinearLayout.LayoutParams garisAtas(float atas) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.PENUH, Math.max(1, Ui.dp(this, 1)));
        p.topMargin = Ui.dp(this, atas);
        return p;
    }

    private void rincian(LinearLayout k, String nama, String isi) {
        LinearLayout b = Ui.baris(this);
        b.addView(Ui.teks(this, nama, 14, R.color.redup), Ui.bagi(this, 0));
        b.addView(Ui.teks(this, isi, 15, R.color.tinta));
        k.addView(b, Ui.lebar(this, 10));
    }

    // ---- Riwayat ----

    private View riwayat(LinearLayout isi) {
        App app = App.dari(this);
        if (app.pantauan().isEmpty()) {
            perbarui = () -> { };
            kosong(isi);
            return null;
        }
        if (app.pantauan(idRiwayat) == null) idRiwayat = app.pantauan().get(0).p.id;
        RiwayatView r = new RiwayatView(this);
        isi.addView(r);
        LinearLayout pilih = Ui.kartu(Ui.baris(this), 14);
        pilih.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 10), 0);
        pilih.setMinimumHeight(Ui.dp(this, 48));
        TextView nama = Ui.teks(this, app.pantauan(idRiwayat).p.nama, 15, R.color.tinta);
        nama.setMaxLines(1);
        pilih.addView(nama);
        pilih.addView(Ui.ikon(this, R.drawable.ic_bawah, R.color.tinta), Ui.ukuran(this, 20, 20, 6));
        pilih.setContentDescription("Pilih mini PC, sekarang " + nama.getText());
        Ui.klik(pilih, v -> {
            PopupMenu m = new PopupMenu(this, pilih);
            for (Pantauan t : app.pantauan()) {
                m.getMenu().add(t.p.nama).setOnMenuItemClickListener(x -> {
                    idRiwayat = t.p.id;
                    buka(RIWAYAT);
                    return true;
                });
            }
            m.show();
        });
        perbarui = () -> {
            Pantauan t = app.pantauan(idRiwayat);
            if (t == null) {
                buka(RIWAYAT);
                return;
            }
            r.segarkan(t);
            app.pref().edit().putLong("dilihat", kejadianTerbaru()).apply();
        };
        return pilih;
    }

    // ---- Pengaturan ----

    private void pengaturan(LinearLayout isi) {
        perbarui = () -> { };
        App app = App.dari(this);
        LinearLayout tampilan = Ui.panel(this);
        tampilan.addView(Ui.judul(this, "Tema", 17));
        tampilan.addView(new Pilihan(this, new String[]{"Ikuti HP", "Terang", "Gelap"},
                java.util.Arrays.asList(IKUTI, TERANG, GELAP).indexOf(app.pref().getString("tema", IKUTI)), i -> {
            app.pref().edit().putString("tema", new String[]{IKUTI, TERANG, GELAP}[i]).apply();
            recreate();
        }), Ui.lebar(this, 12));
        isi.addView(tampilan);

        LinearLayout cek = Ui.panel(this);
        cek.addView(Ui.judul(this, "Cek mini PC tiap", 17));
        int[] detik = {5, 15, 30};
        int kini = app.jedaMs() / 1000;
        cek.addView(new Pilihan(this, new String[]{"5 detik", "15 detik", "30 detik"},
                kini == 5 ? 0 : kini == 15 ? 1 : 2, i -> app.pref().edit().putInt("jeda", detik[i]).apply()),
                Ui.lebar(this, 12));
        cek.addView(Ui.teks(this, "Hanya selama aplikasi terbuka. Makin jarang, makin hemat kuota HP.", 14, R.color.redup),
                Ui.lebar(this, 10));
        isi.addView(cek, Ui.lebar(this, 14));

        LinearLayout t = Ui.panel(this);
        t.addView(Ui.judul(this, "Tailscale", 17));
        t.addView(Ui.teks(this, adaVpn() ? "VPN di HP sedang nyala." : "VPN di HP sedang mati.", 14, R.color.redup),
                Ui.lebar(this, 2));
        t.addView(Ui.tombol(this, "Buka Tailscale", false, v -> bukaTailscale()), Ui.lebar(this, 12));
        isi.addView(t, Ui.lebar(this, 14));

        String versi = "";
        try {
            versi = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            // tidak mungkin untuk paket sendiri
        }
        TextView v = Ui.teks(this, getString(R.string.nama_aplikasi) + " " + versi, 13, R.color.redup);
        v.setGravity(Gravity.CENTER);
        isi.addView(v, Ui.lebar(this, 18));
    }

    /** Latar biru dengan lengkungan halus, atau abu-abu kalau tidak terhubung. */
    private static class LatarHero extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint cat = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path bentuk = new android.graphics.Path(), ombak = new android.graphics.Path();
        private final float radius;
        private boolean nyala = true;

        LatarHero(Context c) {
            radius = Ui.dp(c, 18);
        }

        void nyala(boolean baru) {
            if (nyala == baru) return;
            nyala = baru;
            invalidateSelf();
        }

        @Override
        public void draw(android.graphics.Canvas k) {
            android.graphics.Rect b = getBounds();
            float w = b.width(), h = b.height();
            bentuk.rewind();
            bentuk.addRoundRect(0, 0, w, h, radius, radius, android.graphics.Path.Direction.CW);
            // tanpa ini, warna transparan lengkungan dari gambar sebelumnya ikut memudarkan gradasinya
            cat.setColor(0xFF000000);
            cat.setShader(new android.graphics.LinearGradient(0, 0, w, h * 0.6f, nyala ? 0xFF0A6CFF : 0xFF5F6E88,
                    nyala ? 0xFF5B5CF0 : 0xFF46526A, android.graphics.Shader.TileMode.CLAMP));
            k.drawPath(bentuk, cat);
            cat.setShader(null);
            cat.setColor(0x1FFFFFFF);
            ombak.rewind();
            ombak.moveTo(w * 0.5f, h);
            ombak.cubicTo(w * 0.72f, h * 0.95f, w * 0.72f, h * 0.55f, w, h * 0.5f);
            ombak.lineTo(w, h);
            ombak.close();
            ombak.op(bentuk, android.graphics.Path.Op.INTERSECT);
            k.drawPath(ombak, cat);
        }

        @Override
        public void getOutline(android.graphics.Outline o) {
            o.setRoundRect(getBounds(), radius);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
