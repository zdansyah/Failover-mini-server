package id.failover.pantau;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.UUID;

import id.failover.pantau.core.Perangkat;
import id.failover.pantau.core.Perintah;
import id.failover.pantau.core.Ssh;
import id.failover.pantau.core.SshGagal;

/** Menambah atau mengubah satu mini PC. */
public class UbahActivity extends Layar {
    private Perangkat lama;
    private EditText nama, alamat, lokal, user, password;
    private TextView pesan, sambungkan;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        lama = App.dari(this).cari(getIntent().getStringExtra("id"));
        LinearLayout isi = Ui.layar(this, lama == null ? "Tambah mini PC" : "Ubah " + lama.nama, false, null);
        LinearLayout p = Ui.panel(this);
        isi.addView(p);
        int teks = InputType.TYPE_CLASS_TEXT, polos = teks | InputType.TYPE_TEXT_VARIATION_URI;
        nama = kolom(p, "Nama", "Mini PC 1", null, teks | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        alamat = kolom(p, "IP Tailscale", "100.x.x.x", "Lihat di aplikasi Tailscale.", polos);
        lokal = kolom(p, "IP di rumah (boleh kosong)", "192.168.1.11",
                "Dipakai saat HP ada di WiFi rumah dan Tailscale tidak menjawab.", polos);
        user = kolom(p, "Username Ubuntu", "", null, teks | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        password = kolom(p, "Password Ubuntu", "", lama == null
                        ? "Dipakai sekali untuk memasang kunci HP ini, lalu dilupakan."
                        : "Kosongkan kalau cuma mengubah nama atau IP.",
                teks | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (lama != null) {
            nama.setText(lama.nama);
            alamat.setText(lama.alamat);
            lokal.setText(lama.lokal);
            user.setText(lama.user);
        }
        pesan = Ui.teks(this, "", 14, R.color.merah_tua);
        pesan.setVisibility(View.GONE);
        pesan.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        p.addView(pesan, Ui.lebar(this, 16));
        sambungkan = Ui.tombol(this, "Sambungkan", true, v -> mulai(false));
        p.addView(sambungkan, Ui.lebar(this, 16));
        p.addView(Ui.tombol(this, "Salin kunci HP", false, v -> salinKunci()), Ui.lebar(this, 8));
        if (lama != null) {
            TextView h = Ui.tombol(this, "Hapus mini PC ini", false, v -> tanyaHapus());
            h.setTextColor(getColor(R.color.merah_tua));
            p.addView(h, Ui.lebar(this, 8));
        }
    }

    private EditText kolom(LinearLayout p, String judul, String contoh, String bantuan, int jenis) {
        TextView t = Ui.judul(this, judul, 15);
        p.addView(t, Ui.lebar(this, p.getChildCount() == 0 ? 0 : 16));
        EditText e = new EditText(this);
        e.setId(View.generateViewId());
        t.setLabelFor(e.getId());
        e.setInputType(jenis);
        e.setSingleLine();
        e.setTypeface(android.graphics.Typeface.DEFAULT);
        e.setHint(contoh);
        e.setTextSize(17);
        e.setTextColor(getColor(R.color.tinta));
        e.setHintTextColor(getColor(R.color.redup));
        p.addView(e, Ui.lebar(this, 0));
        if (bantuan != null) p.addView(Ui.teks(this, bantuan, 13, R.color.redup), Ui.lebar(this, 0));
        return e;
    }

    private static String isi(EditText e) {
        return e.getText().toString().trim();
    }

    private void mulai(boolean percayaBaru) {
        Perangkat p = new Perangkat();
        p.id = lama == null ? UUID.randomUUID().toString() : lama.id;
        p.nama = isi(nama);
        p.alamat = isi(alamat);
        p.lokal = isi(lokal);
        p.user = isi(user);
        p.hostKey = lama == null || percayaBaru ? "" : lama.hostKey;
        String sandi = password.getText().toString();
        if (p.nama.isEmpty()) {
            galat("Isi nama mini PC dulu.");
            return;
        }
        if (!p.alamat.matches("[A-Za-z0-9.:-]+")) {
            galat("IP Tailscale belum benar. Contohnya 100.101.102.103.");
            return;
        }
        if (!p.lokal.matches("[A-Za-z0-9.:-]*")) {
            galat("IP di rumah belum benar. Contohnya 192.168.1.11.");
            return;
        }
        if (p.user.isEmpty()) {
            galat("Isi username Ubuntu dulu.");
            return;
        }
        pesan.setVisibility(View.GONE);
        sambungkan.setEnabled(false);
        sambungkan.setText("Menyambung…");
        App app = App.dari(this);
        app.latar(() -> {
            try {
                byte[] kunci = app.kunci();
                if (!sandi.isEmpty()) {
                    Ssh s = new Ssh(p, kunci, sandi, app::terlihat, () -> { });
                    try {
                        if (s.jalankan(Perintah.pasangKunci(Ssh.barisKunci(kunci)), 15000).kode != 0) {
                            throw new java.io.IOException("Login berhasil, tapi kunci tidak bisa disimpan di ~/.ssh mini PC.");
                        }
                    } finally {
                        s.tutup();
                    }
                }
                Ssh s = new Ssh(p, kunci, null, app::terlihat, () -> { });
                try {
                    s.jalankan("true", 10000);
                } finally {
                    s.tutup();
                }
                app.pasang(p);
                runOnUiThread(() -> {
                    Toast.makeText(this, p.nama + " tersambung", Toast.LENGTH_SHORT).show();
                    finish();
                });
            } catch (Exception e) {
                runOnUiThread(() -> gagal(e, !sandi.isEmpty()));
            }
        });
    }

    private void gagal(Exception e, boolean pakaiPassword) {
        if (isFinishing() || isDestroyed()) return;
        sambungkan.setEnabled(true);
        sambungkan.setText("Sambungkan");
        if (!(e instanceof SshGagal)) {
            galat(String.valueOf(e.getMessage()));
            return;
        }
        switch (((SshGagal) e).sebab) {
            case IDENTITAS_BERUBAH:
                new AlertDialog.Builder(this)
                        .setTitle("Identitas mini PC berubah")
                        .setMessage("Ini wajar kalau Ubuntu-nya baru di-install ulang atau IP-nya diganti ke mini PC lain. "
                                + "Kalau tidak merasa mengubah apa pun, jangan lanjut.")
                        .setPositiveButton("Percaya yang baru", (d, w) -> mulai(true))
                        .setNegativeButton("Batal", null).show();
                break;
            case LOGIN_DITOLAK:
                boolean passwordBisa = e.getCause() != null && String.valueOf(e.getCause().getMessage()).contains("password");
                galat(!pakaiPassword ? "Mini PC belum kenal HP ini. Isi password Ubuntu-nya."
                        : passwordBisa ? "Username atau password salah."
                        : "Mini PC ini tidak menerima login password. Tekan Salin kunci HP, tempel sebagai baris baru "
                        + "di ~/.ssh/authorized_keys mini PC, lalu Sambungkan dengan password kosong.");
                break;
            default:
                galat(e.getMessage() + " Pastikan Tailscale nyala di HP dan mini PC, dan SSH sudah terpasang "
                        + "(sudo apt install openssh-server).");
        }
    }

    private void galat(String s) {
        pesan.setText(s);
        pesan.setVisibility(View.VISIBLE);
    }

    private void salinKunci() {
        App app = App.dari(this);
        app.latar(() -> {
            try {
                String baris = Ssh.barisKunci(app.kunci());
                runOnUiThread(() -> {
                    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Kunci HP", baris));
                    Toast.makeText(this, "Kunci HP disalin", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> galat(String.valueOf(e.getMessage())));
            }
        });
    }

    private void tanyaHapus() {
        new AlertDialog.Builder(this)
                .setTitle("Hapus " + lama.nama + "?")
                .setMessage("Mini PC-nya sendiri tidak diapa-apakan. Kunci HP ini juga dicabut dari sana kalau masih terjangkau.")
                .setPositiveButton("Hapus", (d, w) -> hapus())
                .setNegativeButton("Batal", null).show();
    }

    private void hapus() {
        App app = App.dari(this);
        sambungkan.setEnabled(false);
        app.latar(() -> {
            boolean dicabut = false;
            try {
                dicabut = app.ssh(lama).jalankan(Perintah.cabutKunci(Ssh.barisKunci(app.kunci())), 10000).kode == 0;
            } catch (Exception ignored) {
                // tetap dihapus dari HP, pengguna diberi tahu di bawah
            }
            app.hapus(lama.id);
            String t = dicabut ? lama.nama + " dihapus"
                    : lama.nama + " dihapus dari HP. Kuncinya masih ada di mini PC, hapus baris pantau-mini-pc di ~/.ssh/authorized_keys.";
            runOnUiThread(() -> {
                Toast.makeText(this, t, Toast.LENGTH_LONG).show();
                finish();
            });
        });
    }
}
