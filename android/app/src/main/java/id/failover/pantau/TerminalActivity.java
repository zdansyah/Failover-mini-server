package id.failover.pantau;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;

import id.failover.pantau.core.Perintah;
import id.failover.pantau.core.Ssh;

/** Ketik satu perintah, lihat hasilnya. Bukan terminal penuh, jadi nano atau top tidak bisa. */
public class TerminalActivity extends Layar {
    private static final int BATAS_HURUF = 60_000;

    private Pantauan t;
    private final SpannableStringBuilder riwayat = new SpannableStringBuilder();
    private TextView layar;
    private ScrollView gulir;
    private EditText ketik;
    private ImageView kirim;
    private String folder = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        t = App.dari(this).pantauan(getIntent().getStringExtra("id"));
        if (t == null) {
            finish();
            return;
        }
        LinearLayout akar = Ui.kolom(this);
        akar.setFitsSystemWindows(true);
        akar.addView(Ui.kepala(this, "SSH " + t.p.nama, false, null));

        gulir = Ui.kartu(new ScrollView(this), 18);
        layar = Ui.teks(this, "Ketik perintah di bawah, hasilnya muncul di sini. Perintah sudo dan program seperti nano atau top tidak bisa dijalankan dari sini.",
                13, R.color.redup);
        layar.setTextIsSelectable(true);
        layar.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        gulir.addView(layar);
        LinearLayout.LayoutParams pg = new LinearLayout.LayoutParams(Ui.PENUH, 0, 1);
        pg.leftMargin = pg.rightMargin = Ui.dp(this, 16);
        akar.addView(gulir, pg);

        LinearLayout bawah = Ui.baris(this);
        bawah.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 14));
        ketik = Ui.kartu(new EditText(this), 14);
        ketik.setHint("Perintah, misalnya df -h");
        ketik.setHintTextColor(getColor(R.color.redup));
        ketik.setTextColor(getColor(R.color.tinta));
        ketik.setTextSize(15);
        ketik.setTypeface(Typeface.MONOSPACE);
        ketik.setSingleLine();
        ketik.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        ketik.setTypeface(Typeface.MONOSPACE);
        ketik.setImeOptions(EditorInfo.IME_ACTION_SEND);
        ketik.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        ketik.setOnEditorActionListener((v, i, e) -> {
            if (e == null || e.getAction() == android.view.KeyEvent.ACTION_DOWN) kirim();
            return true;
        });
        bawah.addView(ketik, new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1));
        kirim = Ui.ikon(this, R.drawable.ic_mulai, R.color.putih);
        kirim.setBackground(Ui.kotak(this, R.color.biru_tombol, 14));
        int x = Ui.dp(this, 14);
        kirim.setPadding(x, x, x, x);
        kirim.setContentDescription("Jalankan");
        bawah.addView(Ui.klik(kirim, v -> kirim()), Ui.ukuran(this, 50, 50, 10));
        akar.addView(bawah);
        setContentView(akar);
    }

    private void kirim() {
        String p = ketik.getText().toString().trim();
        if (p.isEmpty() || !kirim.isEnabled()) return;
        ketik.setText("");
        kirim.setEnabled(false);
        kirim.setAlpha(0.5f);
        tulis((riwayat.length() == 0 ? "" : "\n") + (folder.isEmpty() ? "~" : folder) + " $ " + p + "\n", R.color.biru);
        App app = App.dari(this);
        String f = folder;
        app.latar(() -> {
            try {
                Ssh.Hasil h = app.ssh(t.p).jalankan(Perintah.terminal(f, p), 30000);
                runOnUiThread(() -> terima(h));
            } catch (IOException e) {
                runOnUiThread(() -> selesai("Tidak ada hasil dalam 30 detik, atau koneksi putus.\n", R.color.merah_tua));
            }
        });
    }

    void terima(Ssh.Hasil h) {
        String o = LayananView.bersih(h.keluaran);
        int i = o.lastIndexOf("\n@@folder ");
        if (i >= 0) {
            folder = o.substring(i + 10).trim();
            o = o.substring(0, i);
        }
        if (o.contains("sudo: a terminal is required")) o = "Perintah sudo belum bisa dari sini. Jalankan lewat aplikasi SSH atau langsung di mini PC.";
        o = o.replaceAll("\\s+$", "");
        if (o.length() > BATAS_HURUF) o = "(dipotong)\n" + o.substring(o.length() - BATAS_HURUF);
        selesai(o.isEmpty() ? h.kode == 0 ? "(selesai, tanpa keluaran)\n" : "(gagal, kode " + h.kode + ")\n" : o + "\n",
                h.kode == 0 ? R.color.tinta : R.color.merah_tua);
    }

    private void selesai(String s, int warna) {
        if (isDestroyed()) return;
        kirim.setEnabled(true);
        kirim.setAlpha(1f);
        tulis(s, warna);
    }

    private void tulis(String s, int warna) {
        int dari = riwayat.length();
        riwayat.append(s);
        riwayat.setSpan(new ForegroundColorSpan(getColor(warna)), dari, riwayat.length(), 0);
        if (riwayat.length() > 2 * BATAS_HURUF) riwayat.delete(0, riwayat.length() - BATAS_HURUF);
        layar.setTypeface(Typeface.MONOSPACE);
        layar.setText(riwayat);
        gulir.post(() -> gulir.fullScroll(View.FOCUS_DOWN));
    }
}
