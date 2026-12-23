package id.failover.pantau;

import android.os.Bundle;
import android.widget.LinearLayout;

/** Layar penuh untuk Docker atau PM2. */
public class DaftarActivity extends Layar {
    private LayananView isi;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Pantauan t = App.dari(this).pantauan(getIntent().getStringExtra("id"));
        String mode = getIntent().getStringExtra("mode");
        if (t == null || mode == null) {
            finish();
            return;
        }
        isi = new LayananView(this, t, mode);
        LinearLayout wadah = Ui.layar(this, mode + " " + t.p.nama, false,
                Ui.tombolIkon(this, R.drawable.ic_restart, "Muat ulang", v -> isi.muat()));
        LinearLayout k = Ui.panel(this);
        k.addView(isi);
        wadah.addView(k);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (isi != null) isi.muat();
    }
}
