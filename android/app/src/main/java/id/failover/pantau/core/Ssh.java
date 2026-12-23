package id.failover.pantau.core;

import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.HostKey;
import com.jcraft.jsch.HostKeyRepository;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.KeyPair;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.UserInfo;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.function.BooleanSupplier;

/** Koneksi SSH ke satu mini PC. Disambungkan saat dibutuhkan, dan dipakai ulang selama masih hidup. */
public class Ssh {
    private static final int SAMBUNG_MS = 7000;
    private static final int KELUARAN_MAKS = 4 * 1024 * 1024;

    public static class Hasil {
        public final String keluaran;
        public final int kode;

        public Hasil(String keluaran, int kode) {
            this.keluaran = keluaran;
            this.kode = kode;
        }
    }

    private final Perangkat p;
    private final byte[] kunci;
    private final String password;
    private final BooleanSupplier boleh;
    private final Runnable identitasDicatat;
    private Session sesi;

    /**
     * @param password         null untuk login pakai kunci
     * @param boleh            false berarti aplikasi sudah ditutup, koneksi baru langsung dilepas
     * @param identitasDicatat dipanggil setelah p.hostKey terisi untuk pertama kali
     */
    public Ssh(Perangkat p, byte[] kunci, String password, BooleanSupplier boleh, Runnable identitasDicatat) {
        this.p = p;
        this.kunci = kunci;
        this.password = password;
        this.boleh = boleh;
        this.identitasDicatat = identitasDicatat;
    }

    /** Menjalankan skrip sh di mini PC. stderr ikut digabung hanya kalau skripnya sendiri yang mengalihkan. */
    public Hasil jalankan(String skrip, int batasMs) throws SshGagal {
        return jalankan(skrip, "", batasMs);
    }

    /** @param masukan dikirim ke stdin, dipakai untuk password supaya tidak terlihat di daftar proses */
    public Hasil jalankan(String skrip, String masukan, int batasMs) throws SshGagal {
        Session s = null;
        ChannelExec ch = null;
        try {
            InputStream masuk;
            for (int coba = 0; ; coba++) {
                s = sambung();
                try {
                    ch = (ChannelExec) s.openChannel("exec");
                    ch.setCommand("sh -c " + Perintah.kutip(skrip));
                    ch.setInputStream(new ByteArrayInputStream(masukan.getBytes(StandardCharsets.UTF_8)));
                    masuk = ch.getInputStream();
                    ch.connect(SAMBUNG_MS);
                    break;
                } catch (JSchException e) {
                    // Koneksi lama ternyata sudah mati, misalnya HP pindah dari WiFi ke data seluler.
                    // Perintahnya belum terkirim, jadi aman diulang sekali. Setelah terkirim tidak pernah diulang.
                    if (coba > 0) throw e;
                    tutup();
                }
            }

            ByteArrayOutputStream isi = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            long batas = System.nanoTime() + batasMs * 1_000_000L;
            while (true) {
                while (masuk.available() > 0) {
                    int n = masuk.read(buf);
                    if (n < 0) break;
                    if (isi.size() < KELUARAN_MAKS) isi.write(buf, 0, n);
                }
                if (ch.isClosed() && masuk.available() == 0) break;
                if (!s.isConnected()) throw new IOException("sesi putus");
                if (System.nanoTime() > batas) throw new IOException("tidak ada jawaban");
                Thread.sleep(15);
            }
            return new Hasil(new String(isi.toByteArray(), StandardCharsets.UTF_8), ch.getExitStatus());
        } catch (SshGagal e) {
            throw e; // sebab aslinya (login ditolak, identitas berubah, dst.) jangan tertimpa
        } catch (JSchException | IOException e) {
            tutup();
            throw new SshGagal(SshGagal.Sebab.TERPUTUS, "Koneksi terputus di tengah jalan.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SshGagal(SshGagal.Sebab.TERPUTUS, "Dibatalkan.", e);
        } finally {
            if (ch != null) ch.disconnect();
        }
    }

    private synchronized Session sambung() throws SshGagal {
        if (sesi != null && sesi.isConnected()) return sesi;
        sesi = null;
        SshGagal gagal = null;
        for (String alamat : new String[]{p.alamat, p.lokal}) {
            if (alamat == null || alamat.isEmpty()) continue;
            try {
                Session s = buka(alamat);
                if (!boleh.getAsBoolean()) {
                    s.disconnect();
                    throw new SshGagal(SshGagal.Sebab.TERPUTUS, "Aplikasi sudah ditutup.", null);
                }
                sesi = s;
                return s;
            } catch (SshGagal e) {
                if (!boleh.getAsBoolean()) throw e;
                // Di WiFi lain, IP lokal bisa milik alat orang. Sebab dari alamat utama lebih berguna.
                if (gagal == null) gagal = e;
            }
        }
        throw gagal != null ? gagal
                : new SshGagal(SshGagal.Sebab.TIDAK_TERJANGKAU, "Alamat mini PC masih kosong.", null);
    }

    private Session buka(String alamat) throws SshGagal {
        CatatanIdentitas catatan = new CatatanIdentitas();
        try {
            JSch jsch = new JSch();
            jsch.setHostKeyRepository(catatan);
            if (password == null) jsch.addIdentity("hp", kunci, null, null);
            Session s = jsch.getSession(p.user, alamat, 22);
            s.setConfig("StrictHostKeyChecking", "yes");
            s.setConfig("PreferredAuthentications", password == null ? "publickey" : "password");
            if (!p.hostKey.isEmpty()) {
                // minta jenis kunci yang sama dengan yang tercatat, supaya bisa dibandingkan
                String tipe = p.hostKey.split(" ")[0];
                s.setConfig("server_host_key", tipe.equals("ssh-rsa") ? "rsa-sha2-512,rsa-sha2-256" : tipe);
            }
            if (password != null) s.setPassword(password);
            s.setServerAliveInterval(5000);
            s.setServerAliveCountMax(2);
            s.setDaemonThread(true);
            s.connect(SAMBUNG_MS);
            if (p.hostKey.isEmpty()) {
                p.hostKey = catatan.dilihat;
                identitasDicatat.run();
            }
            return s;
        } catch (JSchException e) {
            String m = String.valueOf(e.getMessage());
            if (catatan.berubah || (!p.hostKey.isEmpty() && m.contains("server_host_key"))) {
                throw new SshGagal(SshGagal.Sebab.IDENTITAS_BERUBAH,
                        "Identitas mini PC ini berbeda dari yang tercatat.", e);
            }
            if (m.startsWith("Auth ") || m.startsWith("Too many authentication")) {
                throw new SshGagal(SshGagal.Sebab.LOGIN_DITOLAK, "Login ditolak.", e);
            }
            throw new SshGagal(SshGagal.Sebab.TIDAK_TERJANGKAU, "Tidak ada jawaban dari " + alamat + ".", e);
        }
    }

    public synchronized void tutup() {
        if (sesi != null) sesi.disconnect();
        sesi = null;
    }

    /** Membuat kunci baru untuk HP ini. */
    public static byte[] buatKunci() throws JSchException {
        KeyPair k = KeyPair.genKeyPair(new JSch(), KeyPair.ECDSA, 256);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        k.writePrivateKey(o);
        return o.toByteArray();
    }

    /** Baris untuk ~/.ssh/authorized_keys. "restrict" mematikan port forwarding dan terminal. */
    public static String barisKunci(byte[] kunci) throws JSchException {
        KeyPair k = KeyPair.load(new JSch(), kunci, null);
        return "restrict ecdsa-sha2-nistp256 " + Base64.getEncoder().encodeToString(k.getPublicKeyBlob())
                + " pantau-mini-pc";
    }

    /** Percaya saat pertama tersambung, setelah itu kuncinya harus selalu sama. */
    private class CatatanIdentitas implements HostKeyRepository {
        String dilihat = "";
        boolean berubah;

        @Override
        public int check(String host, byte[] key) {
            int n = ((key[0] & 255) << 24) | ((key[1] & 255) << 16) | ((key[2] & 255) << 8) | (key[3] & 255);
            dilihat = new String(key, 4, n, StandardCharsets.US_ASCII) + " " + Base64.getEncoder().encodeToString(key);
            if (p.hostKey.isEmpty() || p.hostKey.equals(dilihat)) return OK;
            berubah = true;
            return CHANGED;
        }

        @Override public void add(HostKey hostkey, UserInfo ui) { }
        @Override public void remove(String host, String type) { }
        @Override public void remove(String host, String type, byte[] key) { }
        @Override public String getKnownHostsRepositoryID() { return "pantau"; }
        @Override public HostKey[] getHostKey() { return new HostKey[0]; }
        @Override public HostKey[] getHostKey(String host, String type) { return new HostKey[0]; }
    }
}
