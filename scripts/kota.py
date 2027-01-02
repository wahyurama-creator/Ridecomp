#!/usr/bin/env python3
"""Tambah kota untuk badge daerah, tanpa rilis (D-380). Caranya: site/kota-sumber/README.md

kota.py baru ID     siapkan site/kota-sumber/ID dari template, misalnya: kota.py baru solo
kota.py buat        ubah semua kota jadi daftar untuk situs, tanda tangani, lalu periksa dengan pembaca app
kota.py coba        buat, lalu tunjukkan yang akan berubah di situs tanpa mengunggah
kota.py unggah      buat, tanya dulu, lalu unggah ke situs dan tunggu sampai tayang
"""
import functools
import html
import json
import pathlib
import re
import sys
import xml.etree.ElementTree

import event
from event import ID, ROOT, Problems

SOURCE = ROOT / "site/kota-sumber"
TEMPLATE = SOURCE / "TEMPLATE"
OUT = ROOT / "site/cities"
PREVIEW = ROOT / "build/kota.html"
HEIGHTS = ROOT / "build/ketinggian"
CREDIT = "Roads and places © OpenStreetMap contributors (ODbL). Heights: Copernicus GLO-30."
# Panjangnya sama dengan CityConfig, supaya salahnya terlihat sebelum pembaca app dijalankan.
MAX_NAME, MAX_TEXT = 24, 48
POINT = r"-?\d{1,2}(?:\.\d+)?\s*,\s*-?\d{1,3}(?:\.\d+)?"
# Nama di isi.ini: nama di app, warna di gambar TEMPLATE.
COLORS = {"langit": ("sky", "#8FD0EA"), "tanah": ("ground", "#3F7D4E"), "tinta": ("ink", "#1B3A24"), "terang": ("light", "#FDF3D0"), "aksen": ("accent", "#7DB08A")}
# Bentuk dan warna perisai di app (Medal.kt, MedalColors.kt), untuk halaman lihat.
SHIELD = "M50 3C62 9 76 12 90 12V50C90 73 73 88 50 97C27 88 10 73 10 50V12C24 12 38 9 50 3Z"
FACE = "M50 9.6C60.3 14.7 72.4 17.3 84.4 17.3V50C84.4 69.8 69.8 82.7 50 90.4C30.2 82.7 15.6 69.8 15.6 50V17.3C27.6 17.3 39.7 14.7 50 9.6Z"
GOT = {"edge": "#5F4A1C", "rim": "#D9B45C"}
LOCKED = {"edge": "#3D3D3D", "rim": "#2A2A2A", "sky": "#1A1A1A", "ground": "#2A2A2A", "ink": "#5F5F5F", "light": "#8A8A8A", "accent": "#747474"}
NUMBER = r"[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?"
# Banyaknya angka di tiap perintah path SVG.
ARGUMENTS = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "S": 4, "Q": 4, "T": 2, "A": 7, "Z": 0}


def find(kind, *rest):
    """Jalan di sekitar titik-titik ini, dari scripts/jalan.js."""
    HEIGHTS.mkdir(parents=True, exist_ok=True)
    found = event.run("node", "scripts/jalan.js", kind, *([str(HEIGHTS)] if kind == "naik" else []), *rest)
    if found.returncode:
        raise Problems([found.stderr.strip()])
    return json.loads(found.stdout)


class Roads:
    """Jalan yang sudah dicari, disimpan di jalan.json. Garis yang sudah tayang jadi tidak berubah sendiri saat petanya berubah."""

    def __init__(self, path):
        self.path, self.used = path, {}
        self.known = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}

    def of(self, spot, *question):
        if self.known.get(spot, {}).get("for") != list(question):
            print(f"Mencari jalan untuk {spot}…")
            self.known[spot] = {"for": list(question), **find(*question)}
            self.save()
        self.used[spot] = self.known[spot]
        return self.known[spot]

    def forget_others(self):
        if self.used != self.known:
            self.known = self.used
            self.save()

    def save(self):
        lines = ",\n".join(f"{json.dumps(spot)}: {json.dumps(found, ensure_ascii=False)}" for spot, found in self.known.items())
        self.path.write_text(f"{{\n{lines}\n}}\n", encoding="utf-8")


def tidy(path):
    """Path SVG dengan angka yang dibulatkan dan dipisah, seperti dibaca app; None kalau bukan path."""
    if re.sub(rf"{NUMBER}|[{''.join(ARGUMENTS)}]|[\s,]", "", path, flags=re.IGNORECASE):
        return None
    parts = []
    for token in re.findall(rf"{NUMBER}|[A-Za-z]", path):
        if token.isalpha():
            parts.append([token])
        elif not parts:
            return None
        else:
            parts[-1].append(f"{round(float(token), 2) + 0.0:g}")
    for command, *numbers in parts:
        count = ARGUMENTS[command.upper()]
        if (not numbers or len(numbers) % count) if count else numbers:
            return None
    if not parts or parts[0][0].upper() != "M":
        return None
    # App minta M besar di depan; pasangan angka sesudah m kecil tetap relatif.
    command, *numbers = parts[0]
    parts[0] = ["M", *numbers[:2]]
    if numbers[2:]:
        parts.insert(1, ["l" if command == "m" else "L", *numbers[2:]])
    return "".join(command + " ".join(numbers) for command, *numbers in parts)


def outline(tag, element):
    """Path dari satu bentuk SVG; None untuk bentuk yang tidak dikenal."""
    of = lambda *keys: [float(element.get(key, 0)) for key in keys]
    if tag == "path":
        return element.get("d", "")
    if tag in ("circle", "ellipse"):
        x, y = of("cx", "cy")
        across, down = of("r", "r") if tag == "circle" else of("rx", "ry")
        return f"M{x - across} {y}a{across} {down} 0 1 0 {2 * across} 0a{across} {down} 0 1 0 {-2 * across} 0Z"
    if tag == "rect":
        x, y, width, height = of("x", "y", "width", "height")
        return f"M{x} {y}h{width}v{height}h{-width}Z"
    if tag == "line":
        return "M{} {}L{} {}".format(*of("x1", "y1", "x2", "y2"))
    if tag in ("polygon", "polyline"):
        return f"M{element.get('points', '')}{'Z' if tag == 'polygon' else ''}"
    return None


def drawing(path, colors):
    """Bentuk di gambar SVG ini untuk app. `colors`: warna di gambar dan artinya."""
    shapes, bad = [], []

    def add(element, paint):
        tag = element.tag.rpartition("}")[2]
        paint = {**paint, **element.attrib}
        if "transform" in element.attrib:
            bad.append("transform tidak bisa dipakai, ubah dulu jadi path biasa")
        elif tag in ("svg", "g"):
            for child in element:
                add(child, {key: paint[key] for key in ("fill", "stroke", "stroke-width") if key in paint})
        elif tag not in ("defs", "title", "desc", "metadata"):
            draw(tag, element, paint)

    def draw(tag, element, paint):
        if tag == "rect" and element.get("rx"):
            return bad.append("sudut bulat di <rect> tidak bisa dipakai, ubah dulu jadi path")
        try:
            source = outline(tag, element)
        except ValueError:
            source = ""
        if source is None:
            return bad.append(f"<{tag}> tidak bisa dipakai, ubah dulu jadi path")
        made = tidy(source)
        if made is None:
            return bad.append(f"{tag} '{source[:30]}' tidak bisa dibaca")
        painted = [(key, paint[key]) for key in ("fill", "stroke") if paint.get(key, "none") != "none"]
        if not painted:
            bad.append("bentuk tanpa warna (fill atau stroke)")
        for key, color in painted:
            if color.upper() not in colors:
                bad.append(f"warna {color} bukan salah satu dari lima warnanya")
                continue
            width = {"stroke": float(paint.get("stroke-width", 1))} if key == "stroke" else {}
            shapes.append({"path": made, "color": colors[color.upper()], **width})

    try:
        root = xml.etree.ElementTree.parse(path).getroot()
    except xml.etree.ElementTree.ParseError as error:
        raise Problems([f"{path.name}: bukan SVG yang bisa dibaca ({error})"]) from error
    if root.get("viewBox", "").split() != ["0", "0", "100", "100"]:
        raise Problems([f'{path.name}: ukurannya harus 100x100 (viewBox="0 0 100 100")'])
    add(root, {})
    if not shapes and not bad:
        bad.append("tidak ada bentuk di dalamnya")
    if bad:
        raise Problems([f"{path.name}: {problem}" for problem in bad])
    return shapes


def read_goal(value, filled, find_road):
    """Yang mencari syarat satu tempat: {"climb": …} atau {"place": …}."""
    point = lambda key: re.sub(r"\s", "", value(key, POINT, "lintang, bujur seperti -7.03365, 110.41785"))
    if filled("bawah", "puncak"):
        points = [point(key) for key in ("bawah", "lewat", "puncak") if key != "lewat" or filled(key)]
        return lambda: climb_of(find_road("naik", *points))
    at, radius = point("titik"), value("radius", r"[5-9]\d|[1-4]\d\d|500", "angka 50 sampai 500")

    def place():
        find_road("tempat", at, radius)
        lat, lon = map(float, at.split(","))
        return {"place": {"lat": lat, "lon": lon, "radiusM": int(radius)}}

    return place


def climb_of(found):
    if found["gainM"] <= 0:
        raise Problems([f"puncak {-found['gainM']} m lebih rendah dari bawah, mungkin tertukar"])
    return {"climb": {"line": found["line"], "gainM": found["gainM"]}}


def read_spot(ini, section, folder, roads):
    """Satu tempat untuk app. Jalannya baru dicari kalau isian lainnya sudah benar."""
    bad = []
    filled = lambda *keys: any(ini.get(section, key, fallback="").strip() for key in keys)
    value = functools.partial(event.value_of, ini, bad, section)

    def text(key, longest):
        found = value(key)
        if len(found) > longest:
            bad.append(f"[{section}] {key} {len(found)} huruf, paling panjang {longest}")
        return found

    if section in ("tanjakan", "tempat"):
        bad.append(f"[{section}] ganti tulisan di kurung siku dengan nama tempatnya, misalnya [gombel]")
    elif not re.fullmatch(ID, section):
        bad.append(f"[{section}] tulisan di kurung siku harus 3 sampai 40 huruf kecil, angka, atau tanda -")
    made = {"id": section, "name": text("nama", MAX_NAME), "title": {language: text(f"judul {language}", MAX_TEXT) for language in ("id", "en")}, "area": text("daerah", MAX_TEXT)}
    is_climb = filled("bawah", "puncak")
    look_up = None
    if is_climb == filled("titik", "radius"):
        bad.append(f"[{section}] isi bawah dan puncak untuk tanjakan, atau titik dan radius untuk tempat")
    else:
        look_up = read_goal(value, filled, functools.partial(roads.of, section))
    colors = {name: value(key, "#[0-9A-Fa-f]{6}", "seperti #7CC7E8").upper() if filled(key) else default for key, (name, default) in COLORS.items()}
    try:
        emblem = {"colors": colors, "shapes": shapes_of(folder / f"{section}.svg", is_climb, colors)}
        if not bad:
            made.update(look_up(), emblem=emblem)
    except Problems as error:
        bad += [f"[{section}] {problem}" for problem in error.args[0]]
    if bad:
        raise Problems(bad)
    return made


def shapes_of(own, is_climb, colors):
    """Gambar milik tempat ini, atau gambar umum dari TEMPLATE."""
    of_template = {color: name for name, color in COLORS.values()}
    if own.exists():
        # Dibalik: dari dua warna yang sama, yang lebih dulu di isi.ini yang dipakai.
        return drawing(own, {**of_template, **{color: name for name, color in reversed(list(colors.items()))}})
    return drawing(TEMPLATE / ("tanjakan.svg" if is_climb else "tempat.svg"), of_template)


def read(folder):
    """Satu kota untuk app; semua yang salah sekaligus dalam satu Problems."""
    ini, bad, spots, roads = event.read_ini(folder), [], [], Roads(folder / "jalan.json")
    name = event.value_of(ini, bad, "kota", "nama")
    if len(name) > MAX_NAME:
        bad.append(f"[kota] nama {len(name)} huruf, paling panjang {MAX_NAME}")
    for section in ini.sections():
        if section != "kota":
            try:
                spots.append(read_spot(ini, section, folder, roads))
            except Problems as error:
                bad += error.args[0]
    if bad:
        raise Problems(bad)
    roads.forget_others()
    return {"id": folder.name, "name": name, "spots": spots}


def collect(source):
    """Semua kota menurut abjad."""
    cities, bad = [], []
    for folder in sorted(path for path in source.iterdir() if path.is_dir() and path.name != TEMPLATE.name):
        try:
            cities.append(read(folder))
        except Problems as error:
            bad += [f"{folder.name}: {problem}" for problem in error.args[0]]
    if bad:
        raise Problems(bad)
    return sorted(cities, key=lambda city: city["name"])


def list_text(cities):
    """Daftar untuk app, satu kota per baris supaya ukurannya kecil."""
    lines = ",\n".join(json.dumps(city, ensure_ascii=False, separators=(",", ":")) for city in cities)
    return f'{{"format":1,"source":{json.dumps(CREDIT, ensure_ascii=False)},"cities":[\n{lines}\n]}}\n'


def preview(cities):
    """Halaman berisi semua badge seperti digambar app: sudah didapat, dan belum."""
    def shield(emblem, colors):
        shapes = "".join(
            f'<path d="{shape["path"]}" fill="none" stroke="{colors[shape["color"]]}" stroke-width="{shape["stroke"]}" stroke-linecap="round" stroke-linejoin="round"/>'
            if "stroke" in shape else f'<path d="{shape["path"]}" fill="{colors[shape["color"]]}"/>' for shape in emblem["shapes"]
        )
        return (
            f'<svg viewBox="0 0 100 100" width="120"><path d="{SHIELD}" fill="{colors["edge"]}"/><path d="{SHIELD}" fill="{colors["rim"]}" transform="translate(50 50) scale(.955) translate(-50 -50)"/>'
            f'<path d="{FACE}" fill="{colors["sky"]}"/>{shapes}</svg>'
        )

    page = ['<!DOCTYPE html><meta charset="utf-8"><title>Badge daerah</title><style>body{background:#0b0b0b;color:#fff;font:15px system-ui;margin:24px}div{display:flex;flex-wrap:wrap;gap:24px}figure{margin:0}</style>']
    for city in cities:
        spots = "".join(
            f'<figure>{shield(spot["emblem"], {**GOT, **spot["emblem"]["colors"]})}{shield(spot["emblem"], LOCKED)}<figcaption>{html.escape(spot["title"]["id"])}</figcaption></figure>'
            for spot in city["spots"]
        )
        page.append(f'<h2>{html.escape(city["name"])}</h2><div>{spots}</div>')
    return "\n".join(page) + "\n"


def describe(folder, city):
    """Ringkasan satu kota, supaya jalan yang salah terlihat sebelum diunggah."""
    print(f"{city['name']} ({city['id']}), {len(city['spots'])} tempat")
    found = json.loads((folder / "jalan.json").read_text(encoding="utf-8"))
    for spot in city["spots"]:
        road = found[spot["id"]]
        names = ", ".join(road["roads"][:4]) + (" dan lainnya" if len(road["roads"]) > 4 else "")
        if "climb" in spot:
            length = road["lengthM"]
            size = f"{length / 1000:.2f} km, naik {road['gainM']} m, rata-rata {road['gainM'] / length * 100:.1f} %".replace(".", ",")
        else:
            size = f"dalam {spot['place']['radiusM']} m"
        print(f"  {spot['title']['id']}: {size}. {names}")


def make():
    event.need(node="brew install node", openssl="brew install openssl")
    cities = collect(SOURCE)
    for city in cities:
        describe(SOURCE / city["id"], city)
    PREVIEW.parent.mkdir(exist_ok=True)
    PREVIEW.write_text(preview(cities), encoding="utf-8")
    print(f"Lihat gambarnya: open {PREVIEW.relative_to(ROOT)}")
    event.prepare(OUT, list_text(cities), {})


def main(arguments):
    if len(arguments) == 2 and arguments[0] == "baru":
        folder = SOURCE / pathlib.Path(arguments[1]).name
        event.new(folder, TEMPLATE)
        print(f"Isi {folder.relative_to(ROOT)}/isi.ini, lalu: scripts/kota.py buat")
    elif arguments in (["buat"], ["coba"], ["unggah"]):
        make()
        if arguments != ["buat"]:
            event.upload(OUT, is_trial=arguments == ["coba"], wait="seminggu")
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    try:
        main(sys.argv[1:])
    except Problems as error:
        sys.exit("\n".join(f"- {problem}" for problem in error.args[0]))
