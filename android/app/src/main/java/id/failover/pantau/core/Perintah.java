package id.failover.pantau.core;

/** Perintah yang dikirim ke mini PC. Hanya nyalakanUlang() yang butuh sudo, dan tidak ada yang mengubah jaringan. */
public final class Perintah {
    private Perintah() { }

    public static String kutip(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static final String AWAL = "export LC_ALL=C PATH=\"$PATH:/usr/local/sbin:/usr/sbin:/sbin\"\n";

    /** Hanya membaca /proc, /sys dan rute, jadi ringan walau diulang tiap 5 detik. */
    public static String status(boolean denganRiwayat) {
        return AWAL
                + "echo @@conf; cat /etc/failover.conf 2>/dev/null\n"
                + "echo @@rute; ip -4 route show default\n"
                + "echo @@service; systemctl is-active failover 2>/dev/null\n"
                // baris pertama grup sesi ini, baris kedua grup menurut /etc/group
                + "echo @@grup; id -nG; id -nG \"$(id -un)\"\n"
                + "echo @@mem; grep -E '^Mem(Total|Available):' /proc/meminfo\n"
                + "echo @@cpu; head -n1 /proc/stat\n"
                + "echo @@nyala; cat /proc/uptime\n"
                + "echo @@disk; df -Pk / | tail -n1\n"
                + "echo @@suhu; for z in /sys/class/thermal/thermal_zone*; do"
                + " [ -r \"$z/temp\" ] && echo \"$(cat \"$z/type\") $(cat \"$z/temp\" 2>/dev/null)\"; done\n"
                + "for h in /sys/class/hwmon/hwmon*; do"
                + " [ -r \"$h/temp1_input\" ] && echo \"$(cat \"$h/name\") $(cat \"$h/temp1_input\" 2>/dev/null)\"; done\n"
                + (denganRiwayat
                ? "echo @@riwayat; journalctl -u failover -n 200 -o short-unix --no-pager 2>&1\n" : "")
                + "echo @@selesai\n";
    }

    public static String docker() {
        return AWAL + "command -v docker >/dev/null || { echo @@tidakada; exit 0; }\n"
                + "docker ps -a --format '{{.Names}}\\t{{.State}}\\t{{.Status}}\\t{{.Image}}' 2>&1\n";
    }

    public static String dockerRestart(String nama) {
        return AWAL + "docker restart " + kutip(nama) + " 2>&1";
    }

    public static String dockerLog(String nama) {
        return AWAL + "docker logs --tail 80 " + kutip(nama) + " 2>&1";
    }

    /**
     * PM2 biasanya dipasang lewat nvm, yang tidak masuk PATH pada SSH tanpa terminal.
     * Kalau daemon PM2 mati jangan dipanggil, karena perintah pm2 apa pun akan menyalakannya.
     */
    private static final String CARI_PM2 = AWAL
            + "B=$(command -v pm2) || for d in \"${NVM_DIR:-$HOME/.nvm}\"/versions/node/*/bin"
            + " \"$HOME\"/.config/nvm/versions/node/*/bin \"$HOME\"/.local/share/fnm/node-versions/*/installation/bin"
            + " \"$HOME\"/.fnm/node-versions/*/installation/bin \"$HOME/.volta/bin\" \"$HOME/n/bin\" /snap/bin"
            + " \"$HOME/.local/bin\" \"$HOME/.npm-global/bin\" \"$HOME/.local/share/pnpm\" \"$HOME/.bun/bin\"; do"
            + " [ -x \"$d/pm2\" ] && B=\"$d/pm2\"; done\n"
            + "[ -n \"$B\" ] || { echo @@tidakada; exit 0; }\n"
            + "PATH=\"$(dirname \"$B\"):$PATH\"\n"
            + "command -v node >/dev/null || for d in \"$HOME\"/.nvm/versions/node/*/bin; do"
            + " [ -x \"$d/node\" ] && PATH=\"$d:$PATH\"; done\n"
            + "kill -0 \"$(cat \"${PM2_HOME:-$HOME/.pm2}/pm2.pid\" 2>/dev/null)\" 2>/dev/null"
            + " || { echo @@mati; exit 0; }\n";

    public static String pm2() {
        return CARI_PM2 + "pm2 jlist 2>&1";
    }

    public static String pm2Restart(int id) {
        return CARI_PM2 + "pm2 restart " + id + " 2>&1";
    }

    public static String pm2Log(int id) {
        return CARI_PM2 + "pm2 logs " + id + " --lines 60 --nostream --raw 2>&1";
    }

    /** Password dikirim lewat stdin. Menjawab @@oke kalau password benar, lalu mini PC mati sedetik kemudian. */
    public static String nyalakanUlang() {
        return AWAL + "sudo -k -S -p '' sh -c 'echo @@oke; (sleep 1; systemctl reboot) >/dev/null 2>&1 &' 2>&1";
    }

    /** Perintah ketikan pengguna. Folder kerja dilaporkan di baris terakhir supaya cd bertahan. */
    public static String terminal(String folder, String perintah) {
        String isi = (folder.isEmpty() ? "" : "cd " + kutip(folder) + " 2>/dev/null\n")
                + "eval " + kutip(perintah) + " 2>&1\nr=$?\nprintf '\\n@@folder %s' \"$PWD\"\nexit $r";
        return AWAL + "exec bash -c " + kutip(isi);
    }

    public static String pasangKunci(String baris) {
        return "umask 077; mkdir -p ~/.ssh && f=~/.ssh/authorized_keys && touch \"$f\" && chmod 600 \"$f\" || exit 1\n"
                + "grep -qxF " + kutip(baris) + " \"$f\" && exit 0\n"
                + "[ -s \"$f\" ] && [ -n \"$(tail -c1 \"$f\")\" ] && echo >>\"$f\"\n"
                + "echo " + kutip(baris) + " >>\"$f\"";
    }

    /** Menghapus hanya baris milik HP ini. File aslinya ditulis ulang setelah salinannya jadi. */
    public static String cabutKunci(String baris) {
        return "umask 077; f=~/.ssh/authorized_keys; [ -f \"$f\" ] || exit 0\n"
                + "t=$(mktemp ~/.ssh/pantau.XXXXXX) || exit 1\n"
                + "grep -vxF " + kutip(baris) + " \"$f\" >\"$t\"\n"
                + "[ $? -le 1 ] && cat \"$t\" >\"$f\"; r=$?; rm -f \"$t\"; exit $r";
    }
}
