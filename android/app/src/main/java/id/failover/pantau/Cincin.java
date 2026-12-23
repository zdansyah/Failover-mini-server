package id.failover.pantau;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Angka di dalam lingkaran, dengan busur sesuai nilainya (0 sampai 100). */
class Cincin extends View {
    private final Paint cat = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String nama, satuan;
    private final int warna;
    private int nilai = -1;

    Cincin(Context c, String nama, String satuan, int warna) {
        super(c);
        this.nama = nama;
        this.satuan = satuan;
        this.warna = warna;
    }

    void isi(int n) {
        nilai = n;
        setContentDescription(nama + " " + (n < 0 ? "tidak diketahui" : n + satuan) + ", tampilkan grafiknya");
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int s = Math.min(MeasureSpec.getSize(w), Ui.dp(getContext(), 104));
        setMeasuredDimension(MeasureSpec.getSize(w), s);
    }

    @Override
    protected void onDraw(Canvas k) {
        float d = getResources().getDisplayMetrics().density, tebal = 6 * d;
        float r = getHeight() / 2f - tebal / 2 - d, x = getWidth() / 2f, y = getHeight() / 2f;
        cat.setStyle(Paint.Style.STROKE);
        cat.setStrokeWidth(tebal);
        cat.setStrokeCap(Paint.Cap.ROUND);
        cat.setColor(getContext().getColor(R.color.garis));
        k.drawCircle(x, y, r, cat);
        cat.setColor(getContext().getColor(warna));
        if (nilai > 0) k.drawArc(x - r, y - r, x + r, y + r, -90, 3.6f * Math.min(100, nilai), false, cat);
        cat.setStyle(Paint.Style.FILL);
        cat.setTextAlign(Paint.Align.CENTER);
        // ukuran huruf ikut besar lingkaran supaya tidak pernah keluar garis
        cat.setTypeface(null);
        cat.setTextSize(r * 0.36f);
        cat.setColor(getContext().getColor(R.color.redup));
        k.drawText(nama, x, y - r * 0.14f, cat);
        cat.setTypeface(Ui.tebal());
        cat.setTextSize(r * 0.5f);
        cat.setColor(getContext().getColor(R.color.tinta));
        k.drawText(nilai < 0 ? "–" : nilai + satuan, x, y + r * 0.42f, cat);
    }
}
