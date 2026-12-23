#!/usr/bin/env bash
# Failover otomatis: MyRepublic (utama) -> HiFi Air (cadangan), untuk Ubuntu, 1 port LAN.
#
#   sudo bash failover.sh install 192.168.1.2   # IP modem HiFi Air
#   sudo failover status
#   sudo failover uninstall
set -u

CONF=/etc/failover.conf
BIN=/usr/local/sbin/failover
UNIT=/etc/systemd/system/failover.service
DNSCONF=/etc/systemd/resolved.conf.d/failover.conf

# IP yang selalu dites LEWAT MyRepublic. Jangan pakai IP yang dipakai sebagai DNS.
TARGETS="9.9.9.10 208.67.220.220"
TEST_BACKUP=149.112.112.10   # hanya dipakai untuk mengetes HiFi Air
METRIC=5                     # lebih kecil dari rute bawaan, jadi menang
INTERVAL=5                   # detik antar pengecekan
FAIL_MAX=3                   # gagal berturut-turut sebelum pindah ke HiFi
OK_MAX=12                    # sukses berturut-turut sebelum balik ke MyRepublic

die() { echo "ERROR: $*" >&2; exit 1; }
need_root() { [ "$(id -u)" = 0 ] || die "jalankan pakai sudo"; }
load() {
  [ -r "$CONF" ] || die "belum di-install"
  # shellcheck disable=SC1090
  . "$CONF"
}

on_backup() { [ -n "$(ip -4 route show default via "$GW2" dev "$IFACE" metric "$METRIC" 2>/dev/null)" ]; }
use_backup() { ip route replace default via "$GW2" dev "$IFACE" metric "$METRIC"; }
use_main() { ip route del default via "$GW2" dev "$IFACE" metric "$METRIC" 2>/dev/null; }

main_ok() {
  local t
  for t in $TARGETS; do
    # rute khusus: tes ini selalu lewat MyRepublic walau internet sedang pakai HiFi
    ip route replace "$t/32" via "$GW1" dev "$IFACE" 2>/dev/null || continue
    ping -n -q -c1 -W2 "$t" >/dev/null 2>&1 && return 0
  done
  return 1
}

cleanup() {
  local t
  use_main
  for t in $TARGETS; do ip route del "$t/32" via "$GW1" dev "$IFACE" 2>/dev/null; done
  return 0
}

run() {
  need_root; load
  local fail=0 ok=0 state=main
  trap 'cleanup; exit 0' TERM INT
  use_main
  echo "Mulai: utama=$GW1 cadangan=$GW2 port=$IFACE"
  while :; do
    if main_ok; then ok=$((ok + 1)); fail=0; else fail=$((fail + 1)); ok=0; fi

    if [ "$state" = main ] && [ "$fail" -ge "$FAIL_MAX" ]; then
      if ping -n -q -c1 -W2 "$GW2" >/dev/null 2>&1 && use_backup; then
        state=backup; echo "MyRepublic mati -> pindah ke HiFi Air"
      elif [ "$fail" = "$FAIL_MAX" ]; then
        echo "MyRepublic mati, tapi modem HiFi Air ($GW2) juga tidak terjangkau"
      fi
    elif [ "$state" = backup ] && [ "$ok" -ge "$OK_MAX" ]; then
      use_main; state=main; echo "MyRepublic normal -> balik ke MyRepublic"
    elif [ "$state" = backup ] && ! on_backup; then
      use_backup   # rute terhapus (mis. jaringan di-restart), pasang lagi
    fi
    sleep "$INTERVAL" & wait $!
  done
}

install_it() {
  need_root
  local GW2="${1:-}" line GW1 IFACE
  [[ "$GW2" =~ ^([0-9]{1,3}\.){3}[0-9]{1,3}$ ]] || die "contoh: sudo bash failover.sh install 192.168.1.2"
  systemctl stop failover 2>/dev/null
  line=$(ip -4 route show default | grep ' via ' | grep -v "via $GW2 " | head -1)
  GW1=$(sed -n 's/.* via \([^ ]*\).*/\1/p' <<<"$line")
  IFACE=$(sed -n 's/.* dev \([^ ]*\).*/\1/p' <<<"$line")
  [ -n "$GW1" ] && [ -n "$IFACE" ] || die "gateway MyRepublic tidak ketemu. Pastikan sekarang online lewat MyRepublic."
  # rute utama harus bermetrik lebih besar dari METRIC, kalau tidak HiFi tidak akan pernah menang
  local m; m=$(sed -n 's/.* metric \([0-9]*\).*/\1/p' <<<"$line")
  [ "${m:-0}" -gt "$METRIC" ] || die "rute utama bermetrik ${m:-0}. Tambahkan 'metric: 100' di netplan dulu."
  echo "Utama (MyRepublic): $GW1   Cadangan (HiFi Air): $GW2   Port: $IFACE"

  [[ "$IFACE" == wl* ]] && echo "PERINGATAN: $IFACE itu WiFi, bukan kabel LAN."
  ip route get "$GW2" | grep -q ' via ' && die "$GW2 beda jaringan dengan $GW1. Samakan dulu IP modem HiFi Air."
  ping -n -q -c2 -W2 "$GW2" >/dev/null 2>&1 || die "modem HiFi Air ($GW2) tidak bisa di-ping. Cek kabel dan IP-nya."
  ip route replace "$TEST_BACKUP/32" via "$GW2" dev "$IFACE"
  if ping -n -q -c3 -W3 "$TEST_BACKUP" >/dev/null 2>&1; then
    echo "OK: internet lewat HiFi Air jalan."
  else
    echo "PERINGATAN: modem HiFi terjangkau, tapi internetnya tidak jalan. Cek kuota/sinyal."
  fi
  ip route del "$TEST_BACKUP/32" via "$GW2" dev "$IFACE" 2>/dev/null

  printf 'GW1=%s\nGW2=%s\nIFACE=%s\n' "$GW1" "$GW2" "$IFACE" >"$CONF"
  [ "$(readlink -f "$0")" = "$BIN" ] || install -m 755 "$0" "$BIN"

  # DNS publik, supaya nama domain tetap jalan saat router MyRepublic tidak ada internet
  mkdir -p "$(dirname "$DNSCONF")"
  printf '[Resolve]\nDNS=1.1.1.1 8.8.8.8\nDomains=~.\n' >"$DNSCONF"
  systemctl restart systemd-resolved

  cat >"$UNIT" <<EOF
[Unit]
Description=Failover MyRepublic ke HiFi Air
After=network-online.target
Wants=network-online.target

[Service]
ExecStart=$BIN run
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF
  systemctl daemon-reload
  systemctl enable failover >/dev/null 2>&1
  systemctl restart failover || die "service gagal jalan, cek: journalctl -u failover"
  echo "Selesai. Cek kapan saja: sudo failover status"
}

status() {
  load
  if on_backup; then echo "Sekarang pakai: HIFI AIR (kuota jalan!)"; else echo "Sekarang pakai: MYREPUBLIC"; fi
  systemctl is-active --quiet failover && echo "Service: aktif" || echo "Service: MATI"
  journalctl -u failover -n 8 --no-pager -o short-iso 2>/dev/null
}

uninstall_it() {
  need_root
  systemctl disable --now failover 2>/dev/null
  rm -f "$UNIT" "$CONF" "$DNSCONF" "$BIN"
  systemctl daemon-reload
  systemctl restart systemd-resolved
  echo "Failover dihapus, jaringan kembali seperti semula."
}

case "${1:-}" in
  install) install_it "${2:-}" ;;
  run) run ;;
  status) status ;;
  uninstall) uninstall_it ;;
  *) echo "Pakai: failover install <IP_HIFI> | status | uninstall" ; exit 1 ;;
esac
