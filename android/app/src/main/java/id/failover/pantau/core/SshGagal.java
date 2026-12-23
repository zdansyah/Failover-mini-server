package id.failover.pantau.core;

import java.io.IOException;

/** Sambungan SSH gagal, dengan sebab yang bisa dijelaskan ke pengguna. */
public class SshGagal extends IOException {
    public enum Sebab { TIDAK_TERJANGKAU, LOGIN_DITOLAK, IDENTITAS_BERUBAH, TERPUTUS }

    public final Sebab sebab;

    public SshGagal(Sebab sebab, String pesan, Throwable asal) {
        super(pesan, asal);
        this.sebab = sebab;
    }
}
