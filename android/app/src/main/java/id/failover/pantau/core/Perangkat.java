package id.failover.pantau.core;

/** Satu mini PC yang dipantau. */
public class Perangkat {
    public String id = "";
    public String nama = "";
    /** IP atau nama Tailscale, dicoba lebih dulu. */
    public String alamat = "";
    /** IP di jaringan rumah, boleh kosong. Dipakai kalau alamat Tailscale tidak menjawab. */
    public String lokal = "";
    public String user = "";
    /** Identitas SSH mini PC ("tipe base64"), dicatat saat pertama tersambung. */
    public String hostKey = "";
}
