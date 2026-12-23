package id.failover.pantau;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

/** Beberapa pilihan sejajar, satu yang aktif berwarna biru. */
class Pilihan extends LinearLayout {
    Pilihan(Context c, String[] nama, int aktif, IntConsumer saatPilih) {
        super(c);
        setBackground(Ui.kotak(c, R.color.ubin, 13));
        for (int i = 0; i < nama.length; i++) {
            int ke = i;
            TextView t = Ui.teks(c, nama[i], 15, R.color.tinta);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dp(c, 48));
            t.setMaxLines(1);
            addView(Ui.klik(t, v -> {
                pilih(ke);
                saatPilih.accept(ke);
            }), Ui.bagi(c, 0));
        }
        pilih(aktif);
    }

    private void pilih(int ke) {
        for (int i = 0; i < getChildCount(); i++) {
            TextView t = (TextView) getChildAt(i);
            t.setSelected(i == ke);
            t.setBackground(i == ke ? Ui.kotak(getContext(), R.color.biru_tombol, 13) : null);
            t.setTextColor(getContext().getColor(i == ke ? R.color.putih : R.color.tinta));
        }
    }
}
