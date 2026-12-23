package id.failover.pantau;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.function.ToIntFunction;

/** Grafik satu ukuran sejak aplikasi dibuka, paling lama satu jam. */
class Grafik extends View {
    /** Jeda lebih lama dari ini berarti aplikasi sempat ditutup, jadi garisnya diputus. */
    private static final long PUTUS_MS = 90_000;
    private static final long PALING_PENDEK_MS = 60_000;
    /** Titik yang berdekatan dirata-rata, supaya grafik panjang tetap mudah dibaca. */
    private static final int TITIK = 60;

    private final Paint cat = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path garis = new Path(), isi = new Path();
    private ArrayDeque<Pantauan.Sampel> data = new ArrayDeque<>();
    private ToIntFunction<Pantauan.Sampel> ukuran = s -> s.cpu;
    private int warna = R.color.biru;
    private String satuan = "%";

    Grafik(Context c) {
        super(c);
    }

    void isi(ArrayDeque<Pantauan.Sampel> data, ToIntFunction<Pantauan.Sampel> ukuran, int warna, String satuan) {
        this.data = data;
        this.ukuran = ukuran;
        this.warna = warna;
        this.satuan = satuan;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 170));
    }

    @Override
    protected void onDraw(Canvas k) {
        float d = getResources().getDisplayMetrics().density;
        float kiri = 46 * d, kanan = getWidth() - 4 * d, atas = 10 * d, bawah = getHeight() - 26 * d;
        cat.setStyle(Paint.Style.FILL);
        cat.setShader(null);
        cat.setTextSize(12 * d);
        for (int i = 0; i <= 2; i++) {
            float y = bawah - (bawah - atas) * i / 2;
            cat.setColor(getContext().getColor(R.color.garis));
            cat.setStrokeWidth(d);
            k.drawLine(kiri, y, kanan, y, cat);
            cat.setColor(getContext().getColor(R.color.redup));
            cat.setTextAlign(Paint.Align.RIGHT);
            k.drawText(50 * i + satuan, kiri - 7 * d, y + 4 * d, cat);
        }
        if (data.isEmpty()) return;
        long akhir = data.peekLast().ms, awal = Math.min(data.peekFirst().ms, akhir - PALING_PENDEK_MS);

        cat.setTextAlign(Paint.Align.CENTER);
        SimpleDateFormat f = new SimpleDateFormat(akhir - awal < 240_000 ? "HH:mm:ss" : "HH:mm", Ui.INDONESIA);
        int label = akhir - awal < 240_000 ? 3 : 4;
        for (int i = 0; i < label; i++) {
            float x = kiri + (kanan - kiri) * i / (label - 1);
            cat.setTextAlign(i == 0 ? Paint.Align.LEFT : i == label - 1 ? Paint.Align.RIGHT : Paint.Align.CENTER);
            k.drawText(f.format(new Date(awal + (akhir - awal) * i / (label - 1))), x, getHeight() - 7 * d, cat);
        }

        garis.rewind();
        isi.rewind();
        long lalu = 0, petak = Math.max(1, (akhir - awal) / TITIK);
        float xLalu = 0;
        double jumlah = 0, waktu = 0;
        int banyak = 0;
        java.util.Iterator<Pantauan.Sampel> semua = data.iterator();
        Pantauan.Sampel s = semua.next();
        while (s != null) {
            Pantauan.Sampel lanjut = semua.hasNext() ? semua.next() : null;
            int n = ukuran.applyAsInt(s);
            if (n >= 0) {
                jumlah += Math.min(100, n);
                waktu += s.ms - awal;
                banyak++;
            }
            boolean sePetak = lanjut != null && (lanjut.ms - awal) / petak == (s.ms - awal) / petak;
            s = lanjut;
            if (sePetak || banyak == 0) continue;
            long ms = awal + (long) (waktu / banyak);
            float x = kiri + (kanan - kiri) * (ms - awal) / (akhir - awal);
            float y = bawah - (bawah - atas) * (float) (jumlah / banyak) / 100;
            jumlah = waktu = banyak = 0;
            if (lalu == 0 || ms - lalu > PUTUS_MS) {
                if (lalu != 0) isi.lineTo(xLalu, bawah);
                garis.moveTo(x, y);
                isi.moveTo(x, bawah);
            } else {
                garis.lineTo(x, y);
            }
            isi.lineTo(x, y);
            lalu = ms;
            xLalu = x;
        }
        if (lalu == 0) return;
        isi.lineTo(xLalu, bawah);
        int w = getContext().getColor(warna) & 0xFFFFFF;
        cat.setShader(new LinearGradient(0, atas, 0, bawah, 0x66000000 | w, 0x11000000 | w, Shader.TileMode.CLAMP));
        cat.setColor(0xFF000000);
        k.drawPath(isi, cat);
        cat.setShader(null);
        cat.setStyle(Paint.Style.STROKE);
        cat.setStrokeWidth(2 * d);
        cat.setStrokeJoin(Paint.Join.ROUND);
        cat.setStrokeCap(Paint.Cap.ROUND);
        cat.setColor(0xFF000000 | w);
        k.drawPath(garis, cat);
    }
}
