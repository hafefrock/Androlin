#!/usr/bin/env python3
"""Mengambil PRoot dari repositori Termux dan menaruhnya di jniLibs (dipanggil Gradle).

Android hanya mengekstrak berkas bernama lib*.so, jadi semuanya diganti nama.
PRoot berlisensi GPL-2.0: https://github.com/termux/proot
"""
import hashlib, os, shutil, subprocess, sys, tempfile, urllib.request

BASE = os.environ.get("TERMUX_BASE", "https://packages.termux.dev/apt/termux-main")
ABIS = {"arm64-v8a": "aarch64", "armeabi-v7a": "arm"}
PREFIX = "data/data/com.termux/files/usr"
PACKAGES = ["proot", "libtalloc", "libandroid-shmem"]


def get(url):
    request = urllib.request.Request(url, headers={"User-Agent": "androlin-build"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def index(arch):
    text = get(f"{BASE}/dists/stable/main/binary-{arch}/Packages").decode()
    result = {}
    for stanza in text.split("\n\n"):
        fields = dict(l.split(": ", 1) for l in stanza.splitlines() if ": " in l and l[0] != " ")
        if fields.get("Package") in PACKAGES:
            result[fields["Package"]] = fields
    return result


def rename_needed(path):
    """libtalloc.so.2 menjadi libtalloc.so; panjang string dijaga dengan NUL."""
    data = open(path, "rb").read()
    old = b"libtalloc.so.2\0"
    open(path, "wb").write(data.replace(old, b"libtalloc.so\0".ljust(len(old), b"\0")))


def main(out):
    for abi, arch in ABIS.items():
        dest = os.path.join(out, abi)
        if os.path.exists(os.path.join(dest, "libproot.so")):
            continue
        os.makedirs(dest, exist_ok=True)
        packages = index(arch)
        with tempfile.TemporaryDirectory() as tmp:
            for name in PACKAGES:
                info = packages[name]
                data = get(f"{BASE}/{info['Filename']}")
                if hashlib.sha256(data).hexdigest() != info["SHA256"]:
                    sys.exit(f"hash {name} tidak cocok")
                deb = os.path.join(tmp, name + ".deb")
                open(deb, "wb").write(data)
                subprocess.run(["dpkg-deb", "-x", deb, tmp], check=True)
                print(f"{arch}: {name} {info['Version']}")
            usr = os.path.join(tmp, PREFIX)
            files = {
                "bin/proot": "libproot.so",
                "libexec/proot/loader": "libproot-loader.so",
                "lib/libtalloc.so.2": "libtalloc.so",
                "lib/libandroid-shmem.so": "libandroid-shmem.so",
            }
            if arch == "aarch64":
                files["libexec/proot/loader32"] = "libproot-loader32.so"
            # libproot.so ditulis terakhir agar unduhan yang terputus diulang.
            for source, target in sorted(files.items(), key=lambda f: f[1] == "libproot.so"):
                copy = os.path.join(dest, target)
                shutil.copyfile(os.path.join(usr, source), copy)
                if target in ("libproot.so", "libtalloc.so"):
                    rename_needed(copy)


if __name__ == "__main__":
    main(sys.argv[1])
