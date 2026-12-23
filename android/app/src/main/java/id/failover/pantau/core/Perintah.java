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

    /**
     * Port yang dibuka, programnya, serta domain dan umur SSL. Hanya membaca, dan tidak butuh sudo:
     * nama service milik user lain dicari dari nomor cgroup-nya, dan SSL dilihat dengan menyapa port 443
     * dari dalam mini PC sendiri, karena file sertifikatnya hanya bisa dibaca root.
     */
    public static String port() {
        return AWAL + "command -v ss >/dev/null || { echo @@tidakada; exit 0; }\n"
                + "P=$(ss -tulnHpe 2>/dev/null)\n"
                + "echo @@port; echo \"$P\"\n"
                + "echo @@cgroup; C=/sys/fs/cgroup; [ -d $C/unified ] && C=$C/unified\n"
                + "set --; for i in $(echo \"$P\" | grep -o 'cgroup:unreachable:[0-9a-f]*' | cut -d: -f3 | sort -u); do"
                + " set -- \"$@\" -o -inum $((0x$i)); done\n"
                + "[ $# -gt 0 ] && { shift; find $C -type d \\( \"$@\" \\) -printf '%i %P\\n' 2>/dev/null; }\n"
                + "echo @@pm2; for f in \"${PM2_HOME:-$HOME/.pm2}\"/pids/*.pid; do"
                + " [ -r \"$f\" ] && echo \"$(cat \"$f\") $(basename \"$f\" .pid)\"; done\n"
                + "echo @@docker; docker ps --format '{{.ID}}\\t{{.Names}}\\t{{.Ports}}' 2>/dev/null\n"
                + "D=$({ cat /etc/nginx/nginx.conf /etc/nginx/conf.d/*.conf /etc/nginx/sites-enabled/* | sed 's/#.*//'"
                + " | tr '\\n{};' ' \\n\\n\\n' | sed -n 's/^[[:space:]]*server_name[[:space:]]*//p'\n"
                + "cat /etc/apache2/sites-enabled/* | sed -n 's/^[[:space:]]*Server\\(Name\\|Alias\\)[[:space:]]*//Ip'\n"
                + "sed -n 's/^\\([^[:space:]({@#][^{]*\\){[[:space:]]*$/\\1/p' /etc/caddy/Caddyfile; } 2>/dev/null"
                + " | tr ' \\t,' '\\n\\n\\n' | sed 's#^https\\{0,1\\}://##; s#[:/].*##'"
                + " | grep -xE '[A-Za-z0-9][A-Za-z0-9.-]*\\.[A-Za-z]{2,}' | sort -u)\n"
                + "A=$(echo \"$P\" | awk '$1==\"tcp\" && $5 ~ /:443$/ {print $5; exit}')\n"
                + "case \"$A\" in '*:443'|0.0.0.0:443|'[::]:443') A=127.0.0.1:443;; esac\n"
                + "ssl() { e=; if [ -n \"$A\" ]; then if command -v openssl >/dev/null; then"
                + " e=$(timeout 4 openssl s_client -connect \"$A\" -servername \"$1\" </dev/null 2>/dev/null"
                + " | openssl x509 -noout -enddate -checkhost \"$1\" 2>/dev/null | tr '\\n' ' '); else e='?'; fi; fi; echo \"$1|$e\"; }\n"
                + "echo @@domain; n=0; for d in $D; do ssl \"$d\" & n=$((n+1)); [ $((n%4)) = 0 ] && wait; done; wait\n"
                + "echo @@selesai\n";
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
