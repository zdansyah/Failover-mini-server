package id.failover.pantau.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StatusTest {
    private static final String CONF = "@@conf\nGW1=192.168.1.1\nGW2=192.168.1.2\nIFACE=enp1s0\nNAME2=\"HiFi Air\"\n";
    private static final String UTAMA = "default via 192.168.1.1 dev enp1s0 proto static metric 100\n";

    private static Status baca(String s) {
        return Status.baca(s, null);
    }

    @Test
    public void jalurUtama() {
        Status s = baca(CONF + "@@rute\n" + UTAMA + "@@service\nactive\n");
        assertEquals(Status.Jalur.UTAMA, s.jalur);
        assertTrue(s.failoverTerpasang);
        assertTrue(s.serviceAktif);
        assertNull(s.riwayat);
    }

    @Test
    public void jalurCadanganMenangKarenaMetricLebihKecil() {
        Status s = baca(CONF + "@@rute\n" + UTAMA + "default via 192.168.1.2 dev enp1s0 metric 5\n@@service\nactive\n");
        assertEquals(Status.Jalur.CADANGAN, s.jalur);
        assertEquals("HiFi Air", s.namaCadangan);
    }

    @Test
    public void ruteTanpaMetricSelaluMenang() {
        Status s = baca(CONF + "@@rute\ndefault via 192.168.1.1 dev enp1s0\ndefault via 192.168.1.2 dev enp1s0 metric 5\n");
        assertEquals(Status.Jalur.UTAMA, s.jalur);
    }

    @Test
    public void tanpaFailoverDanTanpaRute() {
        Status s = baca("@@conf\n@@rute\n" + UTAMA + "@@service\ninactive\n");
        assertFalse(s.failoverTerpasang);
        assertFalse(s.serviceAktif);
        assertEquals(Status.Jalur.LAIN, s.jalur);
        assertEquals("192.168.1.1", s.gateway);
        assertEquals(Status.Jalur.TIDAK_ADA, baca(CONF + "@@rute\n").jalur);
        assertEquals(Status.Jalur.TIDAK_ADA, baca("").jalur);
    }

    @Test
    public void ukuran() {
        String a = "@@mem\nMemTotal: 1000 kB\nMemAvailable: 580 kB\n@@disk\n/dev/sda2 100 56 44 56% /\n@@nyala\n309600.12 100.0\n"
                + "@@suhu\nacpitz 27800\nx86_pkg_temp 51000\niwlwifi_1 60000\n@@cpu\ncpu 100 0 100 800 0 0 0 0 0 0\n";
        Status s = baca(a);
        assertEquals(42, s.ram);
        assertEquals(56, s.disk);
        assertEquals(51, s.suhu);
        assertEquals(309600, s.nyalaDetik);
        assertEquals("CPU butuh dua pembacaan", -1, s.cpu);
        // selisih: 28 sibuk dari 100
        assertEquals(28, Status.baca("@@cpu\ncpu 120 0 108 870 2 0 0 0 0 0\n", s).cpu);
    }

    @Test
    public void riwayat() {
        Status s = baca("@@riwayat\n"
                + "1766500000.1 minipc systemd[1]: Started failover.service - Failover MyRepublic ke HiFi Air.\n"
                + "1766500000.2 minipc failover[12]: Mulai: utama=192.168.1.1 cadangan=192.168.1.2 (HiFi Air) port=enp1s0\n"
                + "1766500100.3 minipc failover[12]: MyRepublic mati -> pindah ke HiFi Air\n"
                + "1766500103.4 minipc failover[12]: PERINGATAN: internet HiFi Air tidak menjawab. Cek kuota/sinyal.\n"
                + "1766500900.5 minipc failover[12]: HiFi Air tidak ada internet, MyRepublic hidup -> balik ke MyRepublic\n");
        assertEquals(4, s.riwayat.size());
        assertEquals(Status.Kejadian.Jenis.BALIK, s.riwayat.get(0).jenis);
        assertEquals(1766500900, s.riwayat.get(0).detik);
        assertEquals(Status.Kejadian.Jenis.MASALAH, s.riwayat.get(1).jenis);
        assertEquals(Status.Kejadian.Jenis.PINDAH, s.riwayat.get(2).jenis);
        assertEquals(Status.Kejadian.Jenis.MULAI, s.riwayat.get(3).jenis);
        assertFalse(s.riwayatDitolak);
        assertTrue(baca("@@riwayat\nNo journal files were opened due to insufficient permissions.\n").riwayatDitolak);
    }

    @Test
    public void sebabGagalTidakTertimpa() throws Exception {
        Perangkat p = new Perangkat();
        p.alamat = "127.0.0.1";
        p.user = "x";
        // aplikasi dianggap tertutup, jadi ditolak sebelum menyentuh jaringan
        Ssh s = new Ssh(p, Ssh.buatKunci(), null, () -> false, () -> { });
        try {
            s.jalankan("true", 1000);
            org.junit.Assert.fail("harusnya gagal");
        } catch (SshGagal e) {
            assertFalse(e.getMessage(), e.getCause() instanceof SshGagal);
        }
    }

    @Test
    public void grupBaruTerdeteksi() {
        assertFalse(baca("@@grup\nbudi adm\nadm budi\n").grupBasi);
        assertTrue(baca("@@grup\nbudi adm\nbudi adm docker\n").grupBasi);
        assertFalse(baca("").grupBasi);
    }

    @Test
    public void dockerBermasalah() {
        Layanan.Daftar d = Layanan.bacaDocker(new Ssh.Hasil("a\trunning\tUp 1 hour (unhealthy)\tx\nb\trestarting\tRestarting (1)\tx\n"
                + "c\trunning\tUp 1 hour (healthy)\tx\n", 0));
        assertTrue(d.isi.get(0).bermasalah);
        assertTrue(d.isi.get(1).bermasalah);
        assertFalse(d.isi.get(2).bermasalah);
    }

    @Test
    public void docker() {
        Layanan.Daftar d = Layanan.bacaDocker(new Ssh.Hasil("web\trunning\tUp 2 hours\tnginx:1\nlama\texited\tExited (0)\tnginx:1\n", 0));
        assertEquals(2, d.isi.size());
        assertTrue(d.isi.get(0).jalan);
        assertFalse(d.isi.get(1).jalan);
        assertEquals(Layanan.Masalah.DITOLAK, Layanan.bacaDocker(new Ssh.Hasil("permission denied while trying", 1)).masalah);
        assertEquals(Layanan.Masalah.BELUM_TERPASANG, Layanan.bacaDocker(new Ssh.Hasil("@@tidakada\n", 0)).masalah);
    }

    @Test
    public void pm2DenganPeringatanVersi() {
        Layanan.Daftar d = Layanan.bacaPm2(new Ssh.Hasil(">>>> In-memory PM2 is out-of-date\n"
                + "[{\"name\":\"toko\",\"pm_id\":3,\"monit\":{\"memory\":50331648},\"pm2_env\":{\"status\":\"online\",\"restart_time\":2}}]\n", 0));
        assertEquals(1, d.isi.size());
        assertEquals(3, d.isi.get(0).id);
        assertTrue(d.isi.get(0).keterangan.startsWith("RAM 48 MB"));
        assertEquals(Layanan.Masalah.TIDAK_JALAN, Layanan.bacaPm2(new Ssh.Hasil("@@mati", 0)).masalah);
        assertEquals(Layanan.Masalah.LAIN, Layanan.bacaPm2(new Ssh.Hasil("rusak", 1)).masalah);
    }

    @Test
    public void kutipAman() {
        assertEquals("'a'\\''; rm -rf /'", Perintah.kutip("a'; rm -rf /"));
    }
}
