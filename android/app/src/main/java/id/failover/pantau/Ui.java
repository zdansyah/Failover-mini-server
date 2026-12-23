package id.failover.pantau;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Potongan tampilan yang dipakai di semua layar. */
final class Ui {
    static final Locale INDONESIA = new Locale("id", "ID");
    static final int PENUH = ViewGroup.LayoutParams.MATCH_PARENT, PAS = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Ui() { }

    static int dp(Context c, float n) {
        return Math.round(n * c.getResources().getDisplayMetrics().density);
    }

    // ---- wadah ----

    static LinearLayout kolom(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout baris(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static GradientDrawable kotak(Context c, int warna, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c.getColor(warna));
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    /** Memberi latar putih membulat dengan bayangan halus. */
    static <T extends View> T kartu(T v, float radius) {
        Context c = v.getContext();
        v.setBackground(kotak(c, R.color.panel, radius));
        v.setElevation(dp(c, 3));
        if (Build.VERSION.SDK_INT >= 28) {
            v.setOutlineSpotShadowColor(0x55426AB0);
            v.setOutlineAmbientShadowColor(0x33426AB0);
        }
        return v;
    }

    static LinearLayout panel(Context c) {
        LinearLayout l = kartu(kolom(c), 18);
        l.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        return l;
    }

    static View garis(Context c) {
        View v = new View(c);
        v.setBackgroundColor(c.getColor(R.color.garis));
        v.setLayoutParams(new LinearLayout.LayoutParams(PENUH, Math.max(1, dp(c, 1))));
        return v;
    }

    static LinearLayout.LayoutParams lebar(Context c, float atas) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(PENUH, PAS);
        p.topMargin = dp(c, atas);
        return p;
    }

    static LinearLayout.LayoutParams bagi(Context c, float kiri) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, PAS, 1);
        p.leftMargin = dp(c, kiri);
        return p;
    }

    static LinearLayout.LayoutParams ukuran(Context c, float l, float t, float kiri) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(l < 0 ? (int) l : dp(c, l), t < 0 ? (int) t : dp(c, t));
        p.leftMargin = dp(c, kiri);
        return p;
    }

    // ---- isi ----

    static TextView teks(Context c, String isi, float sp, int warna) {
        TextView t = new TextView(c);
        t.setText(isi);
        t.setTextSize(sp);
        t.setTextColor(c.getColor(warna));
        t.setLineSpacing(0, 1.1f);
        return t;
    }

    static TextView judul(Context c, String isi, float sp) {
        TextView t = teks(c, isi, sp, R.color.tinta);
        t.setTypeface(tebal());
        return t;
    }

    static Typeface tebal() {
        return Build.VERSION.SDK_INT >= 28 ? Typeface.create(Typeface.SANS_SERIF, 600, false)
                : Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    /** Perintah untuk diketik di mini PC, bisa disalin. */
    static TextView perintah(Context c, String isi) {
        TextView t = teks(c, isi, 14, R.color.tinta);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        t.setBackground(kotak(c, R.color.ubin, 12));
        t.setPadding(dp(c, 14), dp(c, 11), dp(c, 14), dp(c, 11));
        return t;
    }

    static ImageView ikon(Context c, int gambar, int warna) {
        ImageView i = new ImageView(c);
        i.setImageResource(gambar);
        if (warna != 0) i.setImageTintList(ColorStateList.valueOf(c.getColor(warna)));
        return i;
    }

    /** Pil kecil berwarna, misalnya nama internet yang dipakai. */
    static void pil(TextView t, String isi, int latar, int warna) {
        Context c = t.getContext();
        t.setText(isi);
        t.setTextColor(c.getColor(warna));
        t.setBackground(kotak(c, latar, 20));
        t.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 3));
    }

    // ---- yang bisa ditekan ----

    static <T extends View> T klik(T v, View.OnClickListener k) {
        Context c = v.getContext();
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(c.getColor(R.color.garis)), null,
                kotak(c, R.color.tinta, 14)));
        v.setFocusable(true);
        v.setOnClickListener(k);
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View x, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(x, i);
                i.setClassName("android.widget.Button");
            }
        });
        return v;
    }

    static TextView tombol(Context c, String isi, boolean penting, View.OnClickListener k) {
        TextView t = teks(c, isi, 15, penting ? R.color.putih : R.color.tinta);
        t.setTypeface(tebal());
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 48));
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setBackground(kotak(c, penting ? R.color.biru_tombol : R.color.ubin, 14));
        return klik(t, k);
    }

    static ImageView tombolIkon(Context c, int gambar, String nama, View.OnClickListener k) {
        ImageView i = ikon(c, gambar, R.color.tinta);
        int x = dp(c, 11);
        i.setPadding(x, x, x, x);
        i.setContentDescription(nama);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        return klik(i, k);
    }

    // ---- kerangka ----

    /** Kepala layar lanjutan: panah kembali, judul, lalu satu aksi di kanan (boleh null). */
    static LinearLayout kepala(Activity a, String judul, boolean tengah, View aksi) {
        LinearLayout atas = baris(a);
        atas.setPadding(dp(a, 8), dp(a, 10), dp(a, 8), dp(a, 10));
        atas.addView(tombolIkon(a, R.drawable.ic_kembali, "Kembali", v -> a.finish()));
        TextView t = judul(a, judul, 21);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (tengah) t.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        atas.addView(t, bagi(a, 6));
        atas.addView(aksi != null ? aksi : new View(a), aksi != null ? aksi.getLayoutParams() != null
                ? aksi.getLayoutParams() : new LinearLayout.LayoutParams(PAS, PAS) : ukuran(a, tengah ? 48 : 0, 1, 0));
        return atas;
    }

    static LinearLayout gulir(Context c, ScrollView s) {
        s.setClipToPadding(false);
        s.setVerticalScrollBarEnabled(false);
        LinearLayout isi = kolom(c);
        isi.setClipToPadding(false);
        isi.setPadding(dp(c, 16), dp(c, 4), dp(c, 16), dp(c, 28));
        s.addView(isi);
        return isi;
    }

    /** Layar biasa dengan kepala dan isi yang bisa digulir. */
    static LinearLayout layar(Activity a, String judul, boolean tengah, View aksi) {
        LinearLayout akar = kolom(a);
        akar.setFitsSystemWindows(true);
        akar.addView(kepala(a, judul, tengah, aksi));
        ScrollView s = new ScrollView(a);
        LinearLayout isi = gulir(a, s);
        akar.addView(s, new LinearLayout.LayoutParams(PENUH, 0, 1));
        a.setContentView(akar);
        return isi;
    }

    // ---- waktu ----

    static String jam(long detik) {
        return new SimpleDateFormat("HH:mm", INDONESIA).format(new Date(detik * 1000));
    }

    static String hari(long detik) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.ROOT);
        String h = f.format(new Date(detik * 1000));
        java.util.Calendar k = java.util.Calendar.getInstance();
        if (h.equals(f.format(k.getTime()))) return "Hari ini";
        k.add(java.util.Calendar.DAY_OF_MONTH, -1);
        if (h.equals(f.format(k.getTime()))) return "Kemarin";
        return new SimpleDateFormat("EEEE, d MMMM", INDONESIA).format(new Date(detik * 1000));
    }

    static String lama(long detik) {
        long h = detik / 86400, j = detik / 3600 % 24, m = detik / 60 % 60;
        if (h > 0) return h + " hari " + j + " jam";
        if (j > 0) return j + " jam " + m + " menit";
        return m > 0 ? m + " menit" : detik + " detik";
    }
}
