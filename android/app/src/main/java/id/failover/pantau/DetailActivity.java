package id.failover.pantau;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.function.ToIntFunction;

import id.failover.pantau.core.Perintah;
import id.failover.pantau.core.Ssh;
import id.failover.pantau.core.Status;

/** Rincian satu mini PC. */
public class DetailActivity extends Layar {
    private static final String[] NAMA = {"CPU", "RAM", "Disk", "Suhu"};
    private static final int[] WARNA = {R.color.biru, R.color.hijau, R.color.ungu, R.color.merah};

    private final Runnable segarkan = this::perbarui;
    private Pantauan t;
    private TextView keadaan, nyala, internet, masalah, judulGrafik;
    private View titik;
    private LinearLayout pil, resource, layanan, hidup;
    private View sambungLagi;
    private final Cincin[] cincin = new Cincin[4];
    private Grafik grafik;
    private int dipilih;
    private TextView failover;
    private LayananView docker, pm2;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        t = App.dari(this).pantauan(getIntent().getStringExtra("id"));
        if (t == null) {
            finish();
            return;
        }
        ImageView menu = Ui.tombolIkon(this, R.drawable.ic_titik, "Menu lain", null);
        menu.setOnClickListener(v -> menu(menu));
        LinearLayout isi = Ui.layar(this, t.p.nama, true, menu);

        FrameLayout gambar = new FrameLayout(this);
        View alas = new View(this);
        alas.setBackground(Ui.kotak(this, R.color.biru_muda, 80));
        alas.setAlpha(0.6f);
        FrameLayout.LayoutParams pa = new FrameLayout.LayoutParams(Ui.dp(this, 300), Ui.dp(this, 120), Gravity.CENTER);
        gambar.addView(alas, pa);
        gambar.addView(Ui.ikon(this, R.drawable.mini_pc, 0),
                new FrameLayout.LayoutParams(Ui.dp(this, 200), Ui.dp(this, 100), Gravity.CENTER));
        isi.addView(gambar, new LinearLayout.LayoutParams(Ui.PENUH, Ui.dp(this, 136)));

        LinearLayout ringkas = Ui.kartu(Ui.baris(this), 16);
        ringkas.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 6));
        pil = Ui.baris(this);
        pil.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        titik = new View(this);
        pil.addView(titik, Ui.ukuran(this, 11, 11, 0));
        keadaan = Ui.judul(this, "", 15);
        pil.addView(keadaan, Ui.ukuran(this, Ui.PAS, Ui.PAS, 8));
        ringkas.addView(pil);
        nyala = Ui.teks(this, "", 14, R.color.redup);
        nyala.setGravity(Gravity.END);
        ringkas.addView(nyala, Ui.bagi(this, 16));
        LinearLayout.LayoutParams pr = Ui.lebar(this, 12);
        pr.leftMargin = pr.rightMargin = Ui.dp(this, 28);
        isi.addView(ringkas, pr);

        masalah = Ui.teks(this, "", 14, R.color.merah_tua);
        masalah.setGravity(Gravity.CENTER);
        isi.addView(masalah, Ui.lebar(this, 12));

        sambungLagi = Ui.tombol(this, "Sambungkan lagi", true, v -> ubah());
        isi.addView(sambungLagi, Ui.lebar(this, 16));

        // semua di bawah ini butuh mini PC yang menjawab
        hidup = Ui.kolom(this);
        hidup.setClipChildren(false);
        isi.setClipChildren(false);
        isi.addView(hidup, Ui.lebar(this, 0));
        isi = hidup;

        LinearLayout aksi = new LinearLayout(this);
        aksi.setClipChildren(false);
        aksi.addView(aksi("SSH", R.drawable.ic_terminal, R.color.tinta, v ->
                startActivity(new Intent(this, TerminalActivity.class).putExtra("id", t.p.id))), Ui.bagi(this, 0));
        aksi.addView(aksi("Restart", R.drawable.ic_restart, R.color.tinta, v -> tanyaRestart()), Ui.bagi(this, 10));
        aksi.addView(aksi("Docker", R.drawable.ic_docker, R.color.biru, v -> daftar(LayananView.DOCKER)), Ui.bagi(this, 10));
        aksi.addView(aksi("PM2", R.drawable.ic_pm2, R.color.tinta, v -> daftar(LayananView.PM2)), Ui.bagi(this, 10));
        isi.addView(aksi, Ui.lebar(this, 16));

        LinearLayout jalur = Ui.panel(this);
        LinearLayout bj = Ui.baris(this);
        bj.addView(Ui.ikon(this, R.drawable.ic_bumi, R.color.biru), Ui.ukuran(this, 22, 22, 0));
        bj.addView(Ui.teks(this, "Internet", 15, R.color.tinta), Ui.bagi(this, 12));
        internet = Ui.teks(this, "", 14, R.color.tinta);
        bj.addView(internet);
        jalur.addView(bj);
        isi.addView(jalur, Ui.lebar(this, 14));

        LinearLayout port = Ui.panel(this);
        LinearLayout bp = Ui.baris(this);
        bp.addView(Ui.ikon(this, R.drawable.ic_port, R.color.biru), Ui.ukuran(this, 22, 22, 0));
        bp.addView(Ui.teks(this, "Port dan domain", 15, R.color.tinta), Ui.bagi(this, 12));
        bp.addView(Ui.ikon(this, R.drawable.ic_kanan, R.color.redup), Ui.ukuran(this, 22, 22, 0));
        port.addView(bp);
        isi.addView(Ui.klik(port, v -> startActivity(new Intent(this, PortActivity.class).putExtra("id", t.p.id))),
                Ui.lebar(this, 14));

        LinearLayout k = Ui.panel(this);
        k.addView(new Pilihan(this, new String[]{"Resource", "Layanan"}, 0, this::tab));
        resource = Ui.kolom(this);
        LinearLayout c = new LinearLayout(this);
        for (int i = 0; i < 4; i++) {
            int ke = i;
            cincin[i] = Ui.klik(new Cincin(this, NAMA[i], i == 3 ? "°C" : "%", WARNA[i]), v -> {
                dipilih = ke;
                perbarui();
            });
            c.addView(cincin[i], Ui.bagi(this, i == 0 ? 0 : 6));
        }
        resource.addView(c, Ui.lebar(this, 18));
        judulGrafik = Ui.teks(this, "", 14, R.color.redup);
        resource.addView(judulGrafik, Ui.lebar(this, 18));
        grafik = new Grafik(this);
        resource.addView(grafik, Ui.lebar(this, 4));
        k.addView(resource);

        layanan = Ui.kolom(this);
        LinearLayout bf = Ui.baris(this);
        bf.addView(Ui.judul(this, "Failover", 16), Ui.bagi(this, 0));
        failover = Ui.teks(this, "", 13, R.color.tinta);
        bf.addView(failover);
        layanan.addView(bf, Ui.lebar(this, 18));
        docker = new LayananView(this, t, LayananView.DOCKER);
        pm2 = new LayananView(this, t, LayananView.PM2);
        bagian(LayananView.DOCKER, docker);
        bagian(LayananView.PM2, pm2);
        layanan.setVisibility(View.GONE);
        k.addView(layanan);
        isi.addView(k, Ui.lebar(this, 14));
    }

    private void bagian(String nama, View isi) {
        View g = Ui.garis(this);
        ((LinearLayout.LayoutParams) g.getLayoutParams()).topMargin = Ui.dp(this, 16);
        layanan.addView(g);
        layanan.addView(Ui.teks(this, nama, 14, R.color.redup), Ui.lebar(this, 14));
        layanan.addView(isi, Ui.lebar(this, 8));
    }

    private View aksi(String nama, int ikon, int warna, View.OnClickListener klik) {
        LinearLayout l = Ui.kartu(Ui.kolom(this), 16);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, Ui.dp(this, 15), 0, Ui.dp(this, 13));
        l.addView(Ui.ikon(this, ikon, warna), new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));
        TextView n = Ui.teks(this, nama, 14, R.color.tinta);
        n.setMaxLines(1);
        l.addView(n, Ui.ukuran(this, Ui.PAS, Ui.PAS, 0));
        ((LinearLayout.LayoutParams) n.getLayoutParams()).topMargin = Ui.dp(this, 7);
        return Ui.klik(l, klik);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (t == null) return;
        // mini PC ini mungkin baru saja diubah atau dihapus
        App.dari(this).dengar(segarkan);
        perbarui();
    }

    @Override
    protected void onStop() {
        App.dari(this).berhentiDengar(segarkan);
        super.onStop();
    }

    void tab(int i) {
        resource.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        layanan.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        if (i == 1) {
            docker.muat();
            pm2.muat();
        }
    }

    private void perbarui() {
        Pantauan kini = App.dari(this).pantauan(t.p.id);
        if (kini == null) {
            finish();
            return;
        }
        if (kini != t) {
            recreate();
            return;
        }
        boolean on = t.keadaan == Pantauan.Keadaan.ONLINE, off = t.keadaan == Pantauan.Keadaan.OFFLINE;
        KartuPc.warnaiKeadaan(t, titik, keadaan);
        pil.setBackground(Ui.kotak(this, on ? R.color.hijau_muda : off ? R.color.merah_muda : R.color.ubin, 12));
        Status s = t.status;
        nyala.setText(s == null || !on || s.nyalaDetik < 0 ? "" : Ui.lama(s.nyalaDetik));
        // tanpa lama nyala, status diletakkan di tengah supaya tidak berat sebelah
        boolean sendiri = nyala.length() == 0;
        nyala.setVisibility(sendiri ? View.GONE : View.VISIBLE);
        pil.setGravity(sendiri ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams pp = (LinearLayout.LayoutParams) pil.getLayoutParams();
        pp.width = sendiri ? 0 : Ui.PAS;
        pp.weight = sendiri ? 1 : 0;
        pil.setLayoutParams(pp);
        View ringkas = (View) pil.getParent();
        ringkas.setPadding(ringkas.getPaddingLeft(), ringkas.getPaddingTop(), Ui.dp(this, sendiri ? 6 : 16),
                ringkas.getPaddingBottom());
        hidup.setVisibility(off ? View.GONE : View.VISIBLE);
        sambungLagi.setVisibility(t.perluSambungLagi() ? View.VISIBLE : View.GONE);
        nyala.setContentDescription("Sudah nyala " + nyala.getText());
        String m = t.masalah();
        masalah.setText(m);
        masalah.setTextColor(getColor(KartuPc.warnaMasalah(t)));
        masalah.setVisibility(m.isEmpty() ? View.GONE : View.VISIBLE);
        ((View) internet.getParent().getParent()).setVisibility(t.internet().isEmpty() ? View.GONE : View.VISIBLE);
        KartuPc.warnaiInternet(t, internet);
        judulGrafik.setText(NAMA[dipilih] + " sejak aplikasi dibuka");
        ToIntFunction<Pantauan.Sampel> u = dipilih == 0 ? x -> x.cpu : dipilih == 1 ? x -> x.ram
                : dipilih == 2 ? x -> x.disk : x -> x.suhu;
        grafik.isi(t.sampel, u, WARNA[dipilih], dipilih == 3 ? "°" : "%");
        if (s == null) return;
        int[] n = {s.cpu, s.ram, s.disk, s.suhu};
        for (int i = 0; i < 4; i++) cincin[i].isi(n[i]);
        boolean jalan = s.failoverTerpasang && s.serviceAktif;
        Ui.pil(failover, jalan ? "Jalan" : s.failoverTerpasang ? "Mati" : "Belum dipasang",
                jalan ? R.color.hijau_muda : R.color.merah_muda, jalan ? R.color.hijau_tua : R.color.merah_tua);
    }

    private void daftar(String mode) {
        startActivity(new Intent(this, DaftarActivity.class).putExtra("id", t.p.id).putExtra("mode", mode));
    }

    private void ubah() {
        startActivity(new Intent(this, UbahActivity.class).putExtra("id", t.p.id));
    }

    private void menu(View jangkar) {
        PopupMenu m = new PopupMenu(this, jangkar);
        m.getMenu().add("Ubah").setOnMenuItemClickListener(x -> {
            ubah();
            return true;
        });
        m.getMenu().add("Restart failover (lihat caranya)").setOnMenuItemClickListener(x -> {
            new AlertDialog.Builder(this).setTitle("Restart failover")
                    .setMessage("Service ini butuh sudo, jadi jalankan langsung di mini PC:\n\nsudo systemctl restart failover")
                    .setPositiveButton("Tutup", null).show();
            return true;
        });
        m.show();
    }

    private void tanyaRestart() {
        EditText sandi = new EditText(this);
        sandi.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        sandi.setHint("Password Ubuntu " + t.p.user);
        FrameLayout f = new FrameLayout(this);
        f.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        f.addView(sandi);
        new AlertDialog.Builder(this)
                .setTitle("Restart " + t.p.nama + "?")
                .setMessage("Seluruh mini PC dimatikan lalu dinyalakan lagi, dan semua layanan di dalamnya berhenti dulu. "
                        + "Kalau gagal menyala, harus dinyalakan langsung di tempatnya.")
                .setView(f)
                .setPositiveButton("Restart", (d, w) -> restart(sandi.getText().toString()))
                .setNegativeButton("Batal", null).show();
    }

    private void restart(String sandi) {
        App app = App.dari(this);
        app.latar(() -> {
            String pesan;
            try {
                Ssh.Hasil h = app.ssh(t.p).jalankan(Perintah.nyalakanUlang(), sandi + "\n", 20000);
                pesan = h.keluaran.contains("@@oke") ? t.p.nama + " sedang restart"
                        : h.keluaran.contains("not in the sudoers") ? "User " + t.p.user + " tidak boleh memakai sudo."
                        : "Password salah, mini PC tidak jadi di-restart.";
            } catch (IOException e) {
                pesan = String.valueOf(e.getMessage()) + " Cek apakah mini PC jadi restart.";
            }
            String p = pesan;
            runOnUiThread(() -> Toast.makeText(this, p, Toast.LENGTH_LONG).show());
        });
    }
}
