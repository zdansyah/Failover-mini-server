package id.failover.pantau;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;

/** Dasar semua layar: tema terang/gelap sesuai pilihan di Pengaturan. */
abstract class Layar extends Activity {
    static final String IKUTI = "ikuti", TERANG = "terang", GELAP = "gelap";
    private String tema;

    @Override
    protected void attachBaseContext(Context dasar) {
        super.attachBaseContext(dasar);
        tema = App.dari(dasar).pref().getString("tema", IKUTI);
        if (tema.equals(IKUTI)) return;
        Configuration c = new Configuration();
        // kosongkan semua, supaya hanya mode malam yang ditimpa
        c.fontScale = 0;
        c.uiMode = tema.equals(GELAP) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        applyOverrideConfiguration(c);
    }

    @Override
    protected void onStart() {
        super.onStart();
        // tema diganti dari layar lain
        if (!tema.equals(App.dari(this).pref().getString("tema", IKUTI))) recreate();
    }
}
