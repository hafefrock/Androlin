#!/bin/sh
# Purwarupa GUI: Xtigervnc + xterm + noVNC, hanya di 127.0.0.1.
# Pemakaian: gui.sh pasang | gui.sh mulai <sandi 8 karakter>
set -e
PAKET="tigervnc-standalone-server tigervnc-tools novnc websockify xterm xfonts-base matchbox-window-manager"

case "$1" in
pasang)
    export DEBIAN_FRONTEND=noninteractive
    apt-get update
    apt-get install -y --no-install-recommends $PAKET
    echo "Paket GUI terpasang."
    ;;
mulai)
    command -v Xtigervnc >/dev/null && command -v websockify >/dev/null || {
        echo "Paket GUI belum terpasang."
        exit 1
    }
    umask 077
    dir=$(mktemp -d /tmp/androlin-gui.XXXXXX)
    printf '%s\n' "$2" | tigervncpasswd -f > "$dir/sandi"
    rm -f /tmp/.X7-lock /tmp/.X11-unix/X7
    Xtigervnc :7 -localhost=1 -rfbport 5907 -SecurityTypes VncAuth \
        -PasswordFile "$dir/sandi" -geometry 960x600 -depth 24 >"$dir/x.log" 2>&1 &
    x=$!
    trap 'kill $x 2>/dev/null; rm -rf "$dir"' EXIT
    trap 'exit 0' INT TERM HUP
    sleep 2
    kill -0 $x 2>/dev/null || { cat "$dir/x.log"; exit 1; }
    export DISPLAY=:7
    # Pengelola jendela membuat setiap jendela memenuhi layar, termasuk saat ukurannya berubah.
    if command -v matchbox-window-manager >/dev/null; then
        matchbox-window-manager -use_titlebar no >"$dir/wm.log" 2>&1 &
        sleep 1
    else
        echo "Agar jendela memenuhi layar, tekan 'Pasang paket GUI' sekali lagi."
    fi
    xterm -fn 9x15 -geometry 80x24+0+0 &
    echo "GUI siap. Tekan ^C untuk berhenti."
    websockify --web /usr/share/novnc 127.0.0.1:6087 127.0.0.1:5907
    ;;
*)
    echo "Pemakaian: $0 pasang|mulai <sandi>"
    exit 2
    ;;
esac
