package id.failover.pantau;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import id.failover.pantau.core.InfoPort;
import id.failover.pantau.core.Perintah;

/** Port yang terbuka, programnya, dan umur SSL tiap domain. Dimuat saat dibuka saja. */
public class PortActivity extends Layar {
    private Pantauan t;
    private LinearLayout isi;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        t = App.dari(this).pantauan(getIntent().getStringExtra("id"));
        if (t == null) {
            finish();
            return;
        }
        LinearLayout wadah = Ui.layar(this, "Port " + t.p.nama, false,
                Ui.tombolIkon(this, R.drawable.ic_restart, "Muat ulang", v -> muat()));
        isi = Ui.kolom(this);
        isi.setClipToPadding(false);
        isi.setClipChildren(false);
        wadah.addView(isi);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (t != null) muat();
    }

    private void muat() {
        kabar(null, "Memuat…");
        LayananView.jalankan(this, t.p.id, s -> InfoPort.baca(s.jalankan(Perintah.port(), 45000).keluaran), this::tampil,
                e -> kabar("Tidak bisa tersambung", String.valueOf(e.getMessage())));
    }

    private void kabar(String judul, String teks) {
        isi.removeAllViews();
        LinearLayout k = Ui.panel(this);
        if (judul != null) k.addView(Ui.judul(this, judul, 16));
        k.addView(Ui.teks(this, teks, 14, R.color.redup), Ui.lebar(this, judul == null ? 0 : 4));
        isi.addView(k);
    }

    void tampil(InfoPort h) {
        if (h.tanpaSs) {
            kabar("Port tidak bisa dibaca", "Program ss belum ada. Pasang di mini PC:");
            ((LinearLayout) isi.getChildAt(0)).addView(Ui.perintah(this, "sudo apt install iproute2"), Ui.lebar(this, 12));
            return;
        }
        if (h.port.isEmpty()) {
            // SSH yang dipakai aplikasi ini saja sudah satu port, jadi kosong berarti gagal dibaca
            kabar("Port tidak bisa dibaca", "Mini PC tidak mengirim daftar portnya. Coba tekan Muat ulang.");
            return;
        }
        isi.removeAllViews();
        List<InfoPort.Port> luar = new ArrayList<>(), dalam = new ArrayList<>();
        for (InfoPort.Port p : h.port) {
            List<InfoPort.Port> l = p.akses == InfoPort.Akses.DALAM ? dalam : luar;
            InfoPort.Port akhir = l.isEmpty() ? null : l.get(l.size() - 1);
            // nomor yang sama di TCP dan UDP oleh program yang sama cukup ditulis sekali
            if (akhir == null || akhir.nomor != p.nomor || !akhir.program.equals(p.program)) l.add(p);
        }
        if (!h.domain.isEmpty()) {
            LinearLayout k = panel("Domain");
            for (InfoPort.Domain d : h.domain) k.addView(domain(d), Ui.lebar(this, 14));
        }
        if (!luar.isEmpty()) {
            LinearLayout k = panel("Bisa dibuka dari perangkat lain");
            for (InfoPort.Port p : luar) k.addView(port(p), Ui.lebar(this, 14));
        }
        if (!dalam.isEmpty()) {
            LinearLayout k = panel("Hanya di dalam mini PC");
            for (InfoPort.Port p : dalam) k.addView(port(p), Ui.lebar(this, 14));
        }
    }

    private LinearLayout panel(String judul) {
        LinearLayout k = Ui.panel(this);
        TextView j = Ui.judul(this, judul, 17);
        if (android.os.Build.VERSION.SDK_INT >= 28) j.setAccessibilityHeading(true);
        k.addView(j);
        isi.addView(k, Ui.lebar(this, isi.getChildCount() == 0 ? 0 : 14));
        return k;
    }

    private View domain(InfoPort.Domain d) {
        LinearLayout b = Ui.baris(this);
        b.addView(Ui.teks(this, d.nama, 15, R.color.tinta), Ui.bagi(this, 0));
        TextView s = Ui.teks(this, "", 13, R.color.tinta);
        if (d.ssl == InfoPort.Domain.Ssl.ADA) {
            long hari = d.sisaHari(System.currentTimeMillis());
            if (hari < 0) Ui.pil(s, "SSL habis", R.color.merah_muda, R.color.merah_tua);
            else if (hari <= 14) Ui.pil(s, "SSL " + hari + " hari", R.color.oranye_muda, R.color.oranye_tua);
            else Ui.pil(s, "SSL " + hari + " hari", R.color.hijau_muda, R.color.hijau_tua);
        } else {
            Ui.pil(s, d.ssl == InfoPort.Domain.Ssl.TIDAK_ADA ? "Tanpa SSL" : "SSL tidak terbaca", R.color.ubin, R.color.redup);
        }
        b.addView(s, Ui.ukuran(this, Ui.PAS, Ui.PAS, 8));
        return b;
    }

    private View port(InfoPort.Port p) {
        LinearLayout b = Ui.baris(this);
        TextView n = Ui.judul(this, String.valueOf(p.nomor), 15);
        n.setGravity(Gravity.CENTER);
        n.setMinWidth(Ui.dp(this, 64));
        n.setMinHeight(Ui.dp(this, 40));
        n.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        n.setBackground(Ui.kotak(this, p.rawan ? R.color.oranye_muda : R.color.ubin, 12));
        if (p.rawan) n.setTextColor(getColor(R.color.oranye_tua));
        b.addView(n, new LinearLayout.LayoutParams(Ui.PAS, Ui.PAS));

        LinearLayout k = Ui.kolom(this);
        String nama = !p.program.isEmpty() ? p.program : !p.umum.isEmpty() ? p.umum : "Program tidak diketahui";
        k.addView(Ui.teks(this, nama, 15, R.color.tinta));
        String ket = p.rawan ? "Sebaiknya ditutup"
                : p.akses == InfoPort.Akses.TAILSCALE ? "Khusus Tailscale"
                : p.akses == InfoPort.Akses.RUMAH ? "Khusus jaringan rumah"
                : !p.asal.isEmpty() ? p.asal : p.umum.equalsIgnoreCase(nama) ? "" : p.umum;
        if (!ket.isEmpty()) k.addView(Ui.teks(this, ket, 14, p.rawan ? R.color.oranye_tua : R.color.redup));
        b.addView(k, Ui.bagi(this, 12));
        return b;
    }
}
