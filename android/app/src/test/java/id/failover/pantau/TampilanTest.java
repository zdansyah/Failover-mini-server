package id.failover.pantau;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;

import id.failover.pantau.core.Layanan;
import id.failover.pantau.core.Perangkat;
import id.failover.pantau.core.Ssh;
import id.failover.pantau.core.Status;

/** Membuka semua layar dengan data contoh. Potretnya disimpan di app/build/potret. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "in-rID-w411dp-h891dp-xhdpi")
public class TampilanTest {
    private App app;

    @Before
    public void siapkan() {
        System.setProperty("robolectric.pixelCopyRenderMode", "hardware");
        app = (App) RuntimeEnvironment.getApplication();
        tambah("1", "Mini PC 1", "100.101.10.1", "192.168.1.11");
        tambah("2", "Mini PC 2", "100.101.10.2", "");
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private void tambah(String id, String nama, String ip, String lokal) {
        Perangkat p = new Perangkat();
        p.id = id;
        p.nama = nama;
        p.alamat = ip;
        p.lokal = lokal;
        p.user = "budi";
        app.pasang(p);
    }

    static String keluaran(boolean cadangan, int ram, int disk, int suhu, long sibuk, long total) {
        long kini = System.currentTimeMillis() / 1000;
        return "@@conf\nGW1=192.168.1.1\nGW2=192.168.1.2\nNAME2=\"HiFi Air\"\n@@rute\ndefault via 192.168.1.1 dev e metric 100\n"
                + (cadangan ? "default via 192.168.1.2 dev e metric 5\n" : "")
                + "@@service\nactive\n@@mem\nMemTotal: 100 kB\nMemAvailable: " + (100 - ram) + " kB\n@@disk\nx 1 1 1 " + disk
                + "% /\n@@nyala\n309700 1\n@@suhu\nx86_pkg_temp " + suhu + "000\n@@cpu\ncpu " + sibuk + " 0 0 " + (total - sibuk)
                + " 0 0 0 0\n@@riwayat\n" + (kini - 200000) + ".1 pc failover[1]: Mulai: utama\n"
                + (kini - 92000) + ".1 pc failover[1]: MyRepublic mati -> pindah ke HiFi Air\n"
                + (kini - 91000) + ".1 pc failover[1]: PERINGATAN: internet HiFi Air tidak menjawab. Cek kuota/sinyal.\n"
                + (kini - 90000) + ".1 pc failover[1]: MyRepublic normal -> balik ke MyRepublic\n"
                + (cadangan ? (kini - 1620) + ".1 pc failover[1]: MyRepublic mati -> pindah ke HiFi Air\n" : "");
    }

    private void isiData() {
        for (Pantauan t : app.pantauan()) t.berhenti();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Random r = new Random(1);
        for (Pantauan t : app.pantauan()) {
            boolean satu = t.p.id.equals("1");
            t.sampel.clear();
            Status s = null;
            long sibuk = 100, total = 1000;
            for (int i = 0; i < 300; i++) {
                sibuk += i == 299 ? satu ? 28 : 34 : 20 + r.nextInt(25);
                total += 100;
                s = Status.baca(keluaran(satu, satu ? 42 : 47, satu ? 56 : 93, satu ? 51 : 53, sibuk, total), s);
                t.terima(s);
                t.sampel.pollLast();
                t.sampel.add(new Pantauan.Sampel(System.currentTimeMillis() - (299 - i) * 5000L, s));
            }
        }
        app.kabari();
    }

    private <T extends Activity> ActivityController<T> buka(Class<T> k) {
        return Robolectric.buildActivity(k, new Intent().putExtra("id", "1").putExtra("mode", "PM2")).setup();
    }

    private Bitmap potret(Activity a, String nama) throws Exception {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        View v = a.getWindow().getDecorView();
        // digambar beberapa kali seperti di HP, karena ada cacat yang baru muncul di gambar kedua
        for (int i = 0; i < 3; i++) {
            gambarUlang(v);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            v.draw(new android.graphics.Canvas(Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888)));
        }
        gambarUlang(v);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        int[] hasil = {-1};
        PixelCopy.request(a.getWindow(), b, x -> hasil[0] = x, new Handler(Looper.getMainLooper()));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(PixelCopy.SUCCESS, hasil[0]);
        File d = new File("build/potret");
        d.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(d, nama + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
        return b;
    }

    private static void gambarUlang(View v) {
        v.invalidate();
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) gambarUlang(((ViewGroup) v).getChildAt(i));
        }
    }

    static TextView cari(View v, String teks) {
        if (v instanceof TextView && ((TextView) v).getText().toString().contains(teks)
                && v.isShown()) return (TextView) v;
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                TextView t = cari(((ViewGroup) v).getChildAt(i), teks);
                if (t != null) return t;
            }
        }
        return null;
    }

    private static void ada(Activity a, String teks) {
        assertNotNull("tidak ada: " + teks, cari(a.getWindow().getDecorView(), teks));
    }

    private void semuaLayar(String akhiran) throws Exception {
        MainActivity m = buka(MainActivity.class).get();
        isiData();
        ada(m, "HiFi Air & MyRepublic");
        ada(m, "Kuota sedang jalan");
        potret(m, "1-beranda" + akhiran);
        m.buka(MainActivity.PERANGKAT);
        ada(m, "100.101.10.1");
        potret(m, "2-perangkat" + akhiran);
        m.buka(MainActivity.RIWAYAT);
        ada(m, "Pindah ke HiFi Air");
        ada(m, "Kembali ke MyRepublic");
        potret(m, "3-riwayat" + akhiran);
        m.buka(MainActivity.PENGATURAN);
        potret(m, "4-pengaturan" + akhiran);
        DetailActivity d = buka(DetailActivity.class).get();
        isiData();
        ada(d, "3 hari 14 jam");
        potret(d, "5-detail" + akhiran);
        ada(d, "Port dan domain");
        d.tab(1);
        ada(d, "Failover");
        potret(d, "9-layanan" + akhiran);
        TerminalActivity ssh = buka(TerminalActivity.class).get();
        ssh.terima(new Ssh.Hasil("Filesystem  Size  Used Avail Use% Mounted on\n/dev/sda2   234G  131G   92G  56% /\n\n@@folder /home/budi", 0));
        ada(ssh, "/dev/sda2");
        potret(ssh, "10-ssh" + akhiran);
        potret(buka(UbahActivity.class).get(), "6-ubah" + akhiran);
        PortActivity port = buka(PortActivity.class).get();
        port.tampil(id.failover.pantau.core.InfoPort.baca(id.failover.pantau.core.InfoPortTest.contoh()));
        ada(port, "toko.contoh.id");
        ada(port, "SSL habis");
        ada(port, "web-toko");
        ada(port, "Hanya di dalam mini PC");
        potret(port, "12-port" + akhiran);
    }

    @Test
    public void terang() throws Exception {
        semuaLayar("-terang");
    }

    @Test
    public void gelapDariPengaturan() throws Exception {
        app.pref().edit().putString("tema", Layar.GELAP).commit();
        semuaLayar("-gelap");
    }

    @Test
    @Config(qualifiers = "in-rID-w411dp-h891dp-night-xhdpi")
    public void ikutHpGelapDanDipaksaTerang() {
        assertEquals(0xFF0C121D, buka(MainActivity.class).get().getColor(R.color.latar));
        app.pref().edit().putString("tema", Layar.TERANG).commit();
        assertEquals(0xFFEEF3FC, buka(MainActivity.class).get().getColor(R.color.latar));
    }

    @Test
    @Config(qualifiers = "in-rID-w340dp-h720dp-xhdpi", fontScale = 1.3f)
    public void layarKecilHurufBesar() throws Exception {
        semuaLayar("-kecil");
    }

    /** Sentuhan sungguhan di tengah tulisan, seperti jari pengguna. */
    private static void sentuh(Activity a, String teks) {
        // jari menyentuh layar yang sudah selesai disusun
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        View akar = a.getWindow().getDecorView();
        TextView t = cari(akar, teks);
        assertNotNull("tidak ada: " + teks, t);
        int[] x = new int[2];
        t.getLocationInWindow(x);
        long w = android.os.SystemClock.uptimeMillis();
        for (int aksi : new int[]{android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP}) {
            akar.dispatchTouchEvent(android.view.MotionEvent.obtain(w, w + 50, aksi,
                    x[0] + t.getWidth() / 2f, x[1] + t.getHeight() / 2f, 0));
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void menuBawahDanTemaBisaDitekan() {
        MainActivity m = buka(MainActivity.class).get();
        isiData();
        sentuh(m, "Perangkat");
        ada(m, "100.101.10.1");
        sentuh(m, "Riwayat");
        ada(m, "Kemarin");
        sentuh(m, "Pengaturan");
        ada(m, "Ikuti HP");
        sentuh(m, "Beranda");
        ada(m, "Internet aktif");
        sentuh(m, "Pengaturan");
        sentuh(m, "Gelap"); // layar dibuat ulang setelah ini
        assertEquals(Layar.GELAP, app.pref().getString("tema", ""));
    }

    @Test
    public void barisPortMembukaLayarPort() {
        DetailActivity d = buka(DetailActivity.class).get();
        isiData();
        sentuh(d, "Port dan domain");
        assertEquals(PortActivity.class.getName(),
                Shadows.shadowOf(d).getNextStartedActivity().getComponent().getClassName());
    }

    @Test
    public void passwordDisensor() {
        java.util.List<View> kolom = new java.util.ArrayList<>();
        kumpulkan(buka(UbahActivity.class).get().getWindow().getDecorView(), kolom);
        assertEquals(5, kolom.size());
        android.widget.EditText sandi = (android.widget.EditText) kolom.get(4);
        sandi.setText("rahasia");
        assertTrue(sandi.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod);
    }

    private static void kumpulkan(View v, java.util.List<View> hasil) {
        if (v instanceof android.widget.EditText) hasil.add(v);
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) kumpulkan(((ViewGroup) v).getChildAt(i), hasil);
        }
    }

    @Test
    public void daftarPm2() throws Exception {
        DaftarActivity a = buka(DaftarActivity.class).get();
        LayananView v = new LayananView(a, app.pantauan("1"), LayananView.PM2);
        Layanan.Daftar d = Layanan.bacaPm2(new Ssh.Hasil("[{\"name\":\"web toko\",\"pm_id\":0,\"monit\":{\"memory\":50331648},"
                + "\"pm2_env\":{\"status\":\"online\",\"restart_time\":2}},{\"name\":\"bot\",\"pm_id\":1,"
                + "\"pm2_env\":{\"status\":\"stopped\",\"restart_time\":0}}]", 0));
        v.tampil(d);
        LinearLayout isi = Ui.layar(a, "PM2 Mini PC 1", false, null);
        LinearLayout k = Ui.panel(a);
        k.addView(v);
        isi.addView(k);
        ada(a, "web toko");
        ada(a, "Nyalakan");
        potret(a, "11-pm2");
    }

    @Test
    public void offline() throws Exception {
        MainActivity m = buka(MainActivity.class).get();
        isiData();
        Pantauan t = app.pantauan("2");
        t.keadaan = Pantauan.Keadaan.OFFLINE;
        t.galat = new id.failover.pantau.core.SshGagal(id.failover.pantau.core.SshGagal.Sebab.TIDAK_TERJANGKAU, "x", null);
        app.kabari();
        ada(m, "Tidak terjangkau");
        ada(m, "Tailscale di HP belum nyala");
        potret(m, "7-offline");
        t.galat = new id.failover.pantau.core.SshGagal(id.failover.pantau.core.SshGagal.Sebab.LOGIN_DITOLAK, "x", null);
        app.kabari();
        ada(m, "Login ditolak");
        org.junit.Assert.assertNull(cari(m.getWindow().getDecorView(), "Tailscale di HP belum nyala"));
    }

    @Test
    public void kosong() throws Exception {
        app.hapus("1");
        app.hapus("2");
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        MainActivity m = buka(MainActivity.class).get();
        ada(m, "Belum ada mini PC");
        potret(m, "8-kosong");
        assertTrue(app.daftar().isEmpty());
    }

    // ---- tampilan gagal, di ukuran HP pemilik (360dp) ----

    private static id.failover.pantau.core.SshGagal gagal(id.failover.pantau.core.SshGagal.Sebab b) {
        return new id.failover.pantau.core.SshGagal(b, "Tidak ada jawaban dari 100.101.10.1.", null);
    }

    private void semuaGagal(String akhiran) throws Exception {
        app.hapus("2");
        app.pantauan("1").p.nama = "MINI PC";
        for (Pantauan t : app.pantauan()) t.berhenti();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Pantauan t = app.pantauan("1");
        MainActivity m = buka(MainActivity.class).get();
        t.berhenti();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        t.keadaan = Pantauan.Keadaan.MENYAMBUNG;
        t.status = null;
        t.galat = null;
        app.kabari();
        potret(m, "g1-menyambung" + akhiran);
        m.buka(MainActivity.RIWAYAT);
        potret(m, "g2-riwayat-memuat" + akhiran);

        // persis keadaan HP pemilik: failover belum dipasang
        t.terima(Status.baca(keluaran(false, 9, 5, 46, 3, 100).replaceAll("(?s)@@conf.*@@rute", "@@conf\n@@rute")
                .replace("192.168.1.1 ", "192.168.1.2 ").replace("active\n", "inactive\n").replaceAll("(?s)@@riwayat.*", "@@riwayat\n"), null));
        app.kabari();
        potret(m, "g3-riwayat-belum" + akhiran);
        m.buka(MainActivity.BERANDA);
        ada(m, "Terhubung");
        ada(m, "Lewat 192.168.1.2");
        // kartu Internet harus biru pekat walau sudah digambar berkali-kali, dulu memudar sejak gambar kedua
        Bitmap b = potret(m, "g4-tanpa-failover" + akhiran);
        View hero = (View) cari(m.getWindow().getDecorView(), "Terhubung").getParent().getParent().getParent();
        int[] letak = new int[2];
        hero.getLocationInWindow(letak);
        int warna = b.getPixel(letak[0] + 12, letak[1] + hero.getHeight() / 2);
        assertTrue(Integer.toHexString(warna), android.graphics.Color.blue(warna) > 230 && android.graphics.Color.red(warna) < 60);
        DetailActivity d = buka(DetailActivity.class).get();
        t.berhenti();
        potret(d, "g5-detail-tanpa-failover" + akhiran);

        id.failover.pantau.core.SshGagal.Sebab[] sebab = {id.failover.pantau.core.SshGagal.Sebab.TIDAK_TERJANGKAU,
                id.failover.pantau.core.SshGagal.Sebab.LOGIN_DITOLAK, id.failover.pantau.core.SshGagal.Sebab.IDENTITAS_BERUBAH};
        t.keadaan = Pantauan.Keadaan.OFFLINE;
        for (int i = 0; i < 3; i++) {
            t.galat = gagal(sebab[i]);
            app.kabari();
            potret(m, "g" + (6 + i) + "-" + sebab[i].name().toLowerCase(java.util.Locale.ROOT) + akhiran);
        }
        t.galat = gagal(sebab[0]);
        app.kabari();
        potret(d, "g9-detail-offline" + akhiran);
        org.junit.Assert.assertNull(cari(d.getWindow().getDecorView(), "Docker"));
        org.junit.Assert.assertNull(cari(d.getWindow().getDecorView(), "Sambungkan lagi"));
        t.galat = gagal(sebab[1]);
        app.kabari();
        ada(d, "Sambungkan lagi");
        potret(d, "gg-detail-ditolak" + akhiran);
        t.status = null;
        app.kabari();
        potret(m, "ga-offline-dari-awal" + akhiran);
        potret(d, "gb-detail-dari-awal" + akhiran);

        Layanan.Masalah[] mas = {Layanan.Masalah.BELUM_TERPASANG, Layanan.Masalah.DITOLAK, Layanan.Masalah.LAIN};
        for (int i = 0; i < 3; i++) {
            DaftarActivity a = buka(DaftarActivity.class).get();
            LayananView v = new LayananView(a, t, LayananView.DOCKER);
            LinearLayout isi = Ui.layar(a, "Docker MINI PC", false, null);
            LinearLayout k = Ui.panel(a);
            k.addView(v);
            isi.addView(k);
            Layanan.Daftar x = new Layanan.Daftar();
            x.masalah = mas[i];
            x.pesan = "Error response from daemon: Get \"http://%2Fvar%2Frun%2Fdocker.sock/v1.47/containers/json\": context deadline exceeded";
            v.tampil(x);
            potret(a, "gc" + i + "-docker" + akhiran);
        }
        PortActivity port = buka(PortActivity.class).get();
        potret(port, "gd-port-gagal" + akhiran);
        port.tampil(id.failover.pantau.core.InfoPort.baca("@@tidakada\n"));
        potret(port, "ge-port-tanpa-ss" + akhiran);
        UbahActivity u = buka(UbahActivity.class).get();
        java.util.List<View> kolom = new java.util.ArrayList<>();
        kumpulkan(u.getWindow().getDecorView(), kolom);
        ((TextView) kolom.get(1)).setText("100 101");
        cari(u.getWindow().getDecorView(), "Sambungkan").performClick();
        potret(u, "gf-form-salah" + akhiran);
    }

    @Test
    @Config(qualifiers = "in-rID-w360dp-h800dp-xhdpi")
    public void gagalTerang() throws Exception {
        semuaGagal("-terang");
    }

    @Test
    @Config(qualifiers = "in-rID-w360dp-h800dp-xhdpi")
    public void gagalGelap() throws Exception {
        app.pref().edit().putString("tema", Layar.GELAP).commit();
        semuaGagal("-gelap");
    }
}
