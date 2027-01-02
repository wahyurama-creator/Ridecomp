#!/usr/bin/env python3
"""Buat event musiman untuk app, tanpa rilis (D-374). Caranya: site/event-sumber/README.md

event.py baru ID    siapkan site/event-sumber/ID dari template, misalnya: event.py baru merdeka-2027
event.py buat       ubah semua event jadi berkas untuk situs, tanda tangani, lalu periksa dengan pembaca app
event.py coba       buat, lalu tunjukkan yang akan berubah di situs tanpa mengunggah
event.py unggah     buat, tanya dulu, lalu unggah ke situs dan tunggu sampai tayang
"""
import configparser
import datetime
import functools
import hashlib
import html
import json
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOURCE = ROOT / "site/event-sumber"
TEMPLATE = SOURCE / "TEMPLATE"
OUT = ROOT / "site/events"
LIVE = "https://ridecomp.ai.id"
# Nama folder dan id, sama dengan yang diterima app.
ID = "[a-z0-9][a-z0-9-]{2,39}"
# Sama dengan EventImageKind di app: nama di app, lebar, tinggi, batas KB.
IMAGES = {"story": ("story", 1080, 1920, 300), "kotak": ("square", 1080, 1080, 300), "banner": ("banner", 1080, 450, 150), "badge": ("badge", 512, 512, 100)}
CHALLENGES = {"jumlah_ride": "rides", "total_km": "total_km", "satu_ride_km": "longest_km"}
# Panjangnya sama dengan EventConfig, supaya salahnya terlihat sebelum pembaca app dijalankan.
TEXTS = {"nama": ("name", 20), "judul": ("title", 40), "penjelasan": ("description", 240), "badge": ("badge", 40), "judul kartu": ("cardTitle", 40), "kalimat kartu": ("cardSubtitle", 40)}
COLORS = {"judul": "title", "aksen": "accent", "redup": "muted"}
# EventConfig.KEEP_DAYS: ride yang disimpan terlambat masih dihitung.
KEEP_DAYS = 7
QUALITIES = (90, 80, 70, 60, 50, 40)


class Problems(Exception):
    """Daftar kalimat untuk pembuat event atau kota."""


def run(*command, cwd=ROOT):
    return subprocess.run(command, cwd=cwd, capture_output=True, text=True)


def new(folder, template=TEMPLATE):
    if not re.fullmatch(ID, folder.name):
        raise Problems([f"'{folder.name}' tidak bisa dipakai: 3 sampai 40 huruf kecil, angka, atau tanda -"])
    if folder.exists():
        raise Problems([f"{folder} sudah ada"])
    folder.mkdir(parents=True)
    shutil.copy(template / "isi.ini", folder)


def to_webp(path, width, height, max_kb, has_transparency):
    """Isi WebP dengan ukuran yang diminta app; gambar sumber boleh kelipatannya."""
    size = [int(number) for number in re.findall(r"pixel(?:Width|Height): (\d+)", run("sips", "-g", "pixelWidth", "-g", "pixelHeight", str(path)).stdout)]
    if len(size) != 2:
        raise Problems([f"{path.name} tidak bisa dibaca sebagai gambar"])
    if size[0] * height != size[1] * width:
        raise Problems([f"{path.name} berukuran {size[0]}x{size[1]}, harus {width}x{height} atau kelipatannya"])
    flat = [] if has_transparency else ["-blend_alpha", "0x000000"]
    with tempfile.TemporaryDirectory() as temp:
        out = pathlib.Path(temp) / "out.webp"
        for quality in QUALITIES:
            made = run("cwebp", "-quiet", "-q", str(quality), *flat, "-resize", str(width), str(height), str(path), "-o", str(out))
            if made.returncode:
                raise Problems([f"{path.name} tidak bisa diubah ke WebP: {made.stderr.strip()}"])
            if out.stat().st_size <= max_kb * 1024:
                return out.read_bytes()
    raise Problems([f"{path.name} terlalu rumit untuk {max_kb} KB, sederhanakan gambarnya"])


def read_ini(folder):
    ini = configparser.ConfigParser(interpolation=None)
    try:
        ini.read(folder / "isi.ini", encoding="utf-8")
    except configparser.Error as error:
        raise Problems([f"isi.ini tidak bisa dibaca: {error}"]) from error
    return ini


def value_of(ini, bad, section, key, rule=".*", hint="satu baris"):
    """Isi satu baris isi.ini; yang salah ditambahkan ke bad."""
    text = ini.get(section, key, fallback="").strip()
    if not text:
        bad.append(f"[{section}] {key} belum diisi")
    elif not re.fullmatch(rule, text):
        bad.append(f"[{section}] {key} harus {hint}")
    return text


def read(folder):
    """(event untuk app, berkas gambarnya); semua yang salah sekaligus dalam satu Problems."""
    ini, bad = read_ini(folder), []
    value = functools.partial(value_of, ini, bad)

    def day(key):
        text = value("event", key)
        try:
            return datetime.datetime.strptime(text, "%Y-%m-%d").date().isoformat()
        except ValueError:
            if text:
                bad.append(f"[event] {key} harus seperti 2027-08-01")

    made = {"id": folder.name, "start": day("mulai"), "end": day("selesai")}
    kind = value("event", "tantangan", "|".join(CHALLENGES), "jumlah_ride, total_km, atau satu_ride_km")
    target = value("event", "target", "[0-9]{1,6}", "angka saja")
    for section, (name, longest) in TEXTS.items():
        if name == "cardSubtitle" and not any(ini.get(section, language, fallback="").strip() for language in ("id", "en")):
            continue
        made[name] = {language: value(section, language) for language in ("id", "en")}
        bad += [f"[{section}] {language} {len(text)} huruf, paling panjang {longest}" for language, text in made[name].items() if len(text) > longest]
    made["colors"] = {name: value("warna", key, "#[0-9A-Fa-f]{6}", "seperti #FFDF8A") for key, name in COLORS.items()}
    made["hashtag"] = value("event", "tagar", "#[A-Za-z0-9]{2,30}", "# lalu 2 sampai 30 huruf atau angka")
    made["images"], files = {}, {}
    for key, (name, width, height, max_kb) in IMAGES.items():
        found = [path for ending in ("png", "jpg", "jpeg", "webp") for path in [folder / f"{key}.{ending}"] if path.exists()]
        if len(found) != 1:
            bad.append(f"gambar {key} ada lebih dari satu" if found else f"gambar {key} belum ada ({key}.png, .jpg, atau .webp)")
            continue
        try:
            content = to_webp(found[0], width, height, max_kb, has_transparency=key == "badge")
        except Problems as error:
            bad += error.args[0]
            continue
        sha256 = hashlib.sha256(content).hexdigest()
        # Nama ikut berubah bersama gambarnya, supaya salinan lama di cache situs tidak terpakai.
        file = f"{folder.name}-{name}-{sha256[:8]}.webp"
        made["images"][name] = {"file": file, "sha256": sha256}
        files[file] = content
    if bad:
        raise Problems(bad)
    made["challenge"] = {"kind": CHALLENGES[kind], "target": int(target)}
    return made, files


def collect(source, today):
    """Semua event yang belum lama lewat, yang mulai lebih dulu di depan."""
    events, files, bad = [], {}, []
    for folder in sorted(path for path in source.iterdir() if path.is_dir() and path.name != TEMPLATE.name):
        try:
            made, images = read(folder)
        except Problems as error:
            bad += [f"{folder.name}: {problem}" for problem in error.args[0]]
            continue
        if today <= datetime.date.fromisoformat(made["end"]) + datetime.timedelta(days=KEEP_DAYS):
            events.append(made)
            files.update(images)
    if bad:
        raise Problems(bad)
    return sorted(events, key=lambda made: made["start"]), files


def refused(output):
    """Alasan pembaca app menolak, dari keluaran scripts/sign-site.sh; nomornya urutan event atau kota."""
    found = re.search(r"but was:<\[(.*)\]>", html.unescape(output))
    if not found:
        return [output.strip() or "scripts/sign-site.sh gagal"]
    reasons = re.split(r", (?=(?:event|city) \d+: |[a-z0-9-]+\.(?:webp |[a-z0-9-]+: ))", found[1])
    # Gambar event yang ditolak ikut disebut tidak terpakai; itu bukan salahnya.
    return [reason for reason in reasons if not reason.endswith("belongs to no event")]


def need(**tools):
    for tool, fix in tools.items():
        if not shutil.which(tool):
            raise Problems([f"{tool} tidak ada: {fix}"])


def make():
    need(cwebp="brew install webp", sips="hanya ada di Mac", openssl="brew install openssl")
    events, files = collect(SOURCE, datetime.date.today())
    for number, made in enumerate(events, 1):
        print(f"{number}. {made['id']}: {made['start']} sampai {made['end']}, {made['challenge']['kind']} {made['challenge']['target']}")
    prepare(OUT, json.dumps({"format": 1, "events": events}, ensure_ascii=False, indent=1) + "\n", files)


def prepare(out, text, files):
    """Isi folder untuk situs: daftar bertanda tangan yang sudah lolos pembaca app, dan berkas lainnya."""
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir()
    for name, content in files.items():
        (out / name).write_bytes(content)
    (out / f"{out.name}.json").write_text(text, encoding="utf-8")
    print("Menandatangani dan memeriksa dengan pembaca app, sekitar setengah menit…")
    signed = run("scripts/sign-site.sh", out.name)
    if signed.returncode:
        # Semuanya dibuat lagi dari sumbernya; sisa yang salah akan menggagalkan ./gradlew test.
        shutil.rmtree(out)
        raise Problems(refused(signed.stdout + signed.stderr))
    print(f"Berkas siap di {out.relative_to(ROOT)}")


def text_of(path):
    """Isi daftar tanpa baris tanda tangan, yang berubah setiap kali dibuat."""
    return path.read_bytes().partition(b"\n")[2] if path.exists() else None


def upload(out, is_trial, wait):
    """Unggah folder dari prepare. `wait`: paling lambat HP pengguna mengambilnya."""
    signed = out / f"{out.name}.signed"
    with tempfile.TemporaryDirectory() as temp:
        site = pathlib.Path(temp) / "site"
        origin = run("git", "remote", "get-url", "origin").stdout.strip()
        cloned = run("git", "clone", "--quiet", "--depth", "1", "--branch", "gh-pages", origin, str(site))
        if cloned.returncode:
            raise Problems([cloned.stderr.strip()])
        folder = site / out.name
        if text_of(folder / signed.name) == text_of(signed):
            print("Situs sudah sama dengan isi di sini")
            return
        shutil.rmtree(folder, ignore_errors=True)
        folder.mkdir()
        for path in [signed, *out.glob("*.webp")]:
            shutil.copy(path, folder)
        run("git", "add", out.name, cwd=site)
        print("Yang berubah di situs:\n" + run("git", "diff", "--cached", "--stat", cwd=site).stdout)
        if is_trial or input("Unggah ke ridecomp.ai.id? Ketik ya: ").strip().lower() != "ya":
            print("Tidak ada yang diunggah")
            return
        for command in (("git", "commit", "--quiet", "-m", f"chore: update {out.name}"), ("git", "push", "--quiet", "origin", "gh-pages")):
            done = run(*command, cwd=site)
            if done.returncode:
                raise Problems([done.stderr.strip()])
    for _ in range(60):
        try:
            with urllib.request.urlopen(f"{LIVE}/{out.name}/{signed.name}?{time.time_ns()}", timeout=15) as reply:
                if reply.read() == signed.read_bytes():
                    print(f"Tayang. HP pengguna mengambilnya paling lambat {wait} setelah app dibuka")
                    return
        except OSError:
            pass
        time.sleep(15)
    raise Problems(["Sudah diunggah, tapi situs belum menampilkannya setelah 15 menit"])


def main(arguments):
    if len(arguments) == 2 and arguments[0] == "baru":
        folder = SOURCE / pathlib.Path(arguments[1]).name
        new(folder)
        print(f"Isi {folder.relative_to(ROOT)}/isi.ini dan taruh empat gambar di folder itu, lalu: scripts/event.py buat")
    elif arguments in (["buat"], ["coba"], ["unggah"]):
        make()
        if arguments != ["buat"]:
            upload(OUT, is_trial=arguments == ["coba"], wait="sehari")
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    try:
        main(sys.argv[1:])
    except Problems as error:
        sys.exit("\n".join(f"- {problem}" for problem in error.args[0]))
