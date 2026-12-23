package id.failover.pantau.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class InfoPortTest {
    private static String ssl(String nama, int hari) {
        SimpleDateFormat f = new SimpleDateFormat("MMM d HH:mm:ss yyyy 'GMT'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("GMT"));
        // openssl memberi dua spasi untuk tanggal satu angka
        String t = f.format(new Date(System.currentTimeMillis() + hari * 86400000L + 3600000)).replaceFirst(" (\\d) ", "  $1 ");
        return nama + "|notAfter=" + t + " Hostname " + nama + " does match certificate \n";
    }

    /** Bentuknya sama dengan keluaran Perintah.port() di mini PC simulasi. */
    public static String contoh() {
        return "@@port\n"
                + "udp UNCONN 0 0 127.0.0.53%lo:53 0.0.0.0:* uid:991 ino:1 sk:1 cgroup:/system.slice/systemd-resolved.service <->\n"
                + "udp UNCONN 0 0 0.0.0.0:41641 0.0.0.0:* ino:1 sk:1 cgroup:unreachable:1f <->\n"
                + "tcp LISTEN 0 511 0.0.0.0:443 0.0.0.0:* ino:1 sk:1 cgroup:unreachable:8b <->\n"
                + "tcp LISTEN 0 511 [::]:443 [::]:* ino:1 sk:1 cgroup:unreachable:8b v6only:1 <->\n"
                + "tcp LISTEN 0 4096 *:22 *:* ino:1 sk:1 cgroup:unreachable:2 v6only:0 <->\n"
                + "tcp LISTEN 0 511 *:3000 *:* users:((\"node /home/budi\",pid=14710,fd=23)) uid:1000 ino:1 sk:1 cgroup:unreachable:5 v6only:0 <->\n"
                + "tcp LISTEN 0 511 *:3001 *:* users:((\"MainThread\",pid=99,fd=23)) uid:1000 ino:1 sk:1 cgroup:unreachable:5 v6only:0 <->\n"
                + "tcp LISTEN 0 4096 0.0.0.0:9443 0.0.0.0:* ino:1 sk:1 cgroup:unreachable:d7 <->\n"
                + "tcp LISTEN 0 4096 0.0.0.0:8123 0.0.0.0:* ino:1 sk:1 cgroup:unreachable:aa <->\n"
                + "tcp LISTEN 0 244 0.0.0.0:5432 0.0.0.0:* uid:114 ino:1 sk:1 cgroup:unreachable:9e <->\n"
                + "tcp LISTEN 0 511 127.0.0.1:6379 0.0.0.0:* uid:115 ino:1 sk:1 cgroup:/system.slice/redis-server.service <->\n"
                + "tcp LISTEN 0 4096 100.101.10.1:50123 0.0.0.0:* ino:1 sk:1 cgroup:unreachable:1f <->\n"
                + "@@cgroup\n31 system.slice/tailscaled.service\n139 system.slice/nginx.service\n2 init.scope\n"
                + "5 user.slice/user-1000.slice/session-3.scope\n215 system.slice/docker.service\n"
                + "170 system.slice/docker-0123456789abcdef.scope\n158 system.slice/system-postgresql.slice/postgresql@16-main.service\n"
                + "@@pm2\n14710 web-toko-0\n"
                + "@@docker\nba5eba11ba5e\tportainer\t0.0.0.0:9443->9443/tcp, [::]:9443->9443/tcp, 0.0.0.0:8000-8001->8000-8001/tcp\n"
                + "0123456789ab\thomeassistant\t\n"
                + "@@domain\n" + ssl("toko.contoh.id", 62) + ssl("panel.contoh.id", 9) + ssl("lama.contoh.id", -3)
                + "polos.contoh.id|notAfter=Jan  1 00:00:00 2030 GMT Hostname polos.contoh.id does NOT match certificate \n"
                + "@@selesai\n";
    }

    private static InfoPort.Port port(InfoPort i, int n) {
        for (InfoPort.Port p : i.port) if (p.nomor == n) return p;
        throw new AssertionError("tidak ada port " + n);
    }

    @Test
    public void namaProgram() {
        InfoPort i = InfoPort.baca(contoh());
        assertEquals(11, i.port.size()); // IPv4 dan IPv6 digabung
        assertEquals("nginx", port(i, 443).program);
        assertEquals("web-toko", port(i, 3000).program);
        assertEquals("PM2", port(i, 3000).asal);
        assertEquals("node", port(i, 3001).program);
        assertEquals("portainer", port(i, 9443).program);
        assertEquals("homeassistant", port(i, 8123).program); // container dengan jaringan host
        assertEquals("postgresql", port(i, 5432).program);
        assertEquals("tailscaled", port(i, 41641).program);
        // Ubuntu baru membuka port SSH lewat systemd sendiri, jadi cuma kegunaannya yang diketahui
        assertEquals("", port(i, 22).program);
        assertEquals("SSH", port(i, 22).umum);
    }

    @Test
    public void aksesDanRawan() {
        InfoPort i = InfoPort.baca(contoh());
        assertEquals(InfoPort.Akses.SEMUA, port(i, 443).akses);
        assertEquals(InfoPort.Akses.DALAM, port(i, 53).akses);
        assertEquals(InfoPort.Akses.TAILSCALE, port(i, 50123).akses);
        assertTrue(port(i, 5432).rawan);
        assertFalse(port(i, 6379).rawan);
        assertEquals(InfoPort.Akses.DALAM, InfoPort.akses("[::1]"));
        assertEquals(InfoPort.Akses.DALAM, InfoPort.akses("[::ffff:127.0.0.1]"));
        assertEquals(InfoPort.Akses.DALAM, InfoPort.akses("172.17.0.1"));
        assertEquals(InfoPort.Akses.RUMAH, InfoPort.akses("192.168.1.11%enp1s0"));
        assertEquals(InfoPort.Akses.RUMAH, InfoPort.akses("[fe80::1]%enp1s0"));
        assertEquals(InfoPort.Akses.TAILSCALE, InfoPort.akses("[fd7a:115c:a1e0::1]"));
        assertEquals(InfoPort.Akses.SEMUA, InfoPort.akses("*"));
        assertEquals(InfoPort.Akses.SEMUA, InfoPort.akses("100.20.1.1"));
    }

    @Test
    public void umurSsl() {
        InfoPort i = InfoPort.baca(contoh());
        long kini = System.currentTimeMillis();
        assertEquals("lama.contoh.id", i.domain.get(0).nama);
        assertTrue(i.domain.get(0).sisaHari(kini) < 0);
        assertEquals(9, i.domain.get(1).sisaHari(kini));
        assertEquals(InfoPort.Domain.Ssl.TIDAK_ADA, i.domain.get(2).ssl); // dijawab sertifikat domain lain
        assertEquals(62, i.domain.get(3).sisaHari(kini));
        assertEquals(InfoPort.Domain.Ssl.TIDAK_TERBACA, InfoPort.baca("@@domain\na.id|?\n").domain.get(0).ssl);
    }

    @Test
    public void tanpaSs() {
        assertTrue(InfoPort.baca("@@tidakada\n").tanpaSs);
        assertTrue(InfoPort.baca("").port.isEmpty());
    }
}
