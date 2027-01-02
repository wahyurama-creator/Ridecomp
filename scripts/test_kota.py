"""Test kota.py. Jalankan: python3 scripts/test_kota.py"""
import configparser
import json
import pathlib
import tempfile
import unittest
from unittest import mock

import event
import kota

CLIMB = {"line": [[-7.03365, 110.41785], [-7.04177, 110.42222]], "gainM": 115, "lengthM": 1102, "roads": ["Jalan Setiabudi"]}
PLACE = {"roads": ["Jalan Pandanaran", "Jalan Pahlawan"]}
VALUES = {
    "kota": {"nama": "Solo"},
    "gombel": {"nama": "Gombel", "judul id": "Tanjakan Gombel", "judul en": "Gombel climb", "daerah": "Banyumanik",
               "bawah": "-7.03365, 110.41785", "puncak": "-7.04177,110.42222"},
    "balai-kota": {"nama": "Balai Kota", "judul id": "Balai Kota", "judul en": "City hall", "daerah": "Pusat kota",
                   "titik": "-6.9904, 110.4229", "radius": "170", "langit": "#102030"},
}


def svg(*shapes, box="0 0 100 100"):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{box}" fill="none">{"".join(shapes)}</svg>'


class KotaTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.source = pathlib.Path(temp.name)
        self.folder = self.source / "solo"
        event.new(self.folder, kota.TEMPLATE)
        find = mock.patch.object(kota, "find", side_effect=lambda kind, *rest: CLIMB if kind == "naik" else PLACE)
        self.find = find.start()
        self.addCleanup(find.stop)

    def fill(self, without=(), **changes):
        ini = configparser.ConfigParser(interpolation=None)
        ini.read_dict({name: dict(values) for name, values in VALUES.items() if name not in without})
        for key, value in changes.items():
            ini["gombel"][key.replace("_", " ")] = value
        with (self.folder / "isi.ini").open("w", encoding="utf-8") as file:
            ini.write(file)

    def problems(self):
        with self.assertRaises(event.Problems) as raised:
            kota.collect(self.source)
        return raised.exception.args[0]

    def shapes(self, *shapes, **options):
        (self.folder / "gombel.svg").write_text(svg(*shapes, **options), encoding="utf-8")
        return kota.collect(self.source)[0]["spots"][0]["emblem"]["shapes"]

    def test_an_empty_template_says_what_to_fill_in(self):
        problems = self.problems()

        self.assertIn("solo: [kota] nama belum diisi", problems)
        self.assertIn("solo: [tanjakan] ganti tulisan di kurung siku dengan nama tempatnya, misalnya [gombel]", problems)
        self.assertIn("solo: [tempat] judul en belum diisi", problems)
        self.find.assert_not_called()

    def test_a_filled_in_template_becomes_a_city_of_the_app(self):
        self.fill()

        city = kota.collect(self.source)[0]

        self.assertEqual(("solo", "Solo", ["gombel", "balai-kota"]), (city["id"], city["name"], [spot["id"] for spot in city["spots"]]))
        climb, place = city["spots"]
        self.assertEqual({"line": CLIMB["line"], "gainM": 115}, climb["climb"])
        self.assertEqual({"id": "Tanjakan Gombel", "en": "Gombel climb"}, climb["title"])
        self.assertEqual({"lat": -6.9904, "lon": 110.4229, "radiusM": 170}, place["place"])
        self.assertNotIn("place", climb)
        # Without drawings and colours of their own they get those of the template.
        self.assertEqual({"sky", "ground", "ink", "light", "accent"}, set(climb["emblem"]["colors"]))
        self.assertEqual("#102030", place["emblem"]["colors"]["sky"])
        self.assertNotEqual(climb["emblem"]["shapes"], place["emblem"]["shapes"])

    def test_cities_are_listed_by_name(self):
        self.fill()
        ini = (self.folder / "isi.ini").read_text(encoding="utf-8")
        event.new(self.source / "zz-bandung", kota.TEMPLATE)
        (self.source / "zz-bandung/isi.ini").write_text(ini.replace("Solo", "Bandung"), encoding="utf-8")

        self.assertEqual(["Bandung", "Solo"], [city["name"] for city in kota.collect(self.source)])

    def test_a_road_is_looked_up_once(self):
        self.fill()
        kota.collect(self.source)
        kota.collect(self.source)
        self.assertEqual([mock.call("naik", "-7.03365,110.41785", "-7.04177,110.42222"), mock.call("tempat", "-6.9904,110.4229", "170")], self.find.call_args_list)

        self.fill(lewat="-7.035, 110.42")
        kota.collect(self.source)
        self.assertEqual(mock.call("naik", "-7.03365,110.41785", "-7.035,110.42", "-7.04177,110.42222"), self.find.call_args)

        # What is no longer a spot is not kept.
        self.fill(without=["balai-kota"])
        kota.collect(self.source)
        self.assertEqual(["gombel"], list(json.loads((self.folder / "jalan.json").read_text(encoding="utf-8"))))

    def test_what_was_found_is_kept_when_another_spot_fails(self):
        self.fill()
        self.find.side_effect = [CLIMB, event.Problems(["Server peta sedang sibuk"])]
        self.assertEqual(["solo: [balai-kota] Server peta sedang sibuk"], self.problems())

        self.find.side_effect = [PLACE]
        self.assertEqual(2, len(kota.collect(self.source)[0]["spots"]))

    def test_wrong_values_are_explained(self):
        self.fill(nama="Gombel yang panjang sekali", bawah="7°01'S", puncak="-7.04177", langit="jingga")

        self.assertEqual([
            "solo: [gombel] nama 26 huruf, paling panjang 24",
            "solo: [gombel] bawah harus lintang, bujur seperti -7.03365, 110.41785",
            "solo: [gombel] puncak harus lintang, bujur seperti -7.03365, 110.41785",
            "solo: [gombel] langit harus seperti #7CC7E8",
        ], self.problems())

    def test_a_spot_is_either_a_climb_or_a_place(self):
        self.fill(titik="-7.0, 110.4")
        both = self.problems()
        self.fill(bawah="", puncak="")

        self.assertEqual(both, self.problems())
        self.assertEqual(["solo: [gombel] isi bawah dan puncak untuk tanjakan, atau titik dan radius untuk tempat"], both)

    def test_a_climb_that_goes_down_is_explained(self):
        self.fill()
        self.find.side_effect = lambda kind, *rest: {**CLIMB, "gainM": -115} if kind == "naik" else PLACE

        self.assertEqual(["solo: [gombel] puncak 115 m lebih rendah dari bawah, mungkin tertukar"], self.problems())

    def test_a_drawing_uses_the_colours_of_the_spot_or_of_the_template(self):
        self.fill(tanah="#8a3b1c")

        shapes = self.shapes('<path d="M16 62L64 31Z" fill="#8A3B1C"/>', f'<g stroke="{kota.COLORS["terang"][1]}" stroke-width="2.2"><path d="M42 82L48 70"/></g>')

        self.assertEqual([{"path": "M16 62L64 31Z", "color": "ground"}, {"path": "M42 82L48 70", "color": "light", "stroke": 2.2}], shapes)

    def test_of_two_equal_colours_the_first_counts(self):
        self.fill(tanah="#62C466", aksen="#62C466")

        self.assertEqual("ground", self.shapes('<path d="M1 2Z" fill="#62C466"/>')[0]["color"])

    def test_other_shapes_become_paths(self):
        self.fill()
        fill = f'fill="{kota.COLORS["tinta"][1]}"'

        paths = [shape["path"] for shape in self.shapes(
            f'<circle cx="50" cy="40" r="6" {fill}/>', f'<ellipse cx="50" cy="40" rx="6" ry="3" {fill}/>', f'<rect x="10" y="20" width="30" height="5" {fill}/>',
            f'<line x1="1" y1="2" x2="3" y2="4" stroke="{kota.COLORS["tinta"][1]}"/>', f'<polygon points="1,2 3,4 5,6" {fill}/>',
        )]

        self.assertEqual(["M44 40a6 6 0 1 0 12 0a6 6 0 1 0 -12 0Z", "M44 40a6 3 0 1 0 12 0a6 3 0 1 0 -12 0Z", "M10 20h30v5h-30Z", "M1 2L3 4", "M1 2L3 4 5 6Z"], paths)

    def test_a_path_is_written_as_the_app_reads_it(self):
        self.assertEqual("M1.23 -4L0 0.5 2 3c1 2 3 4 5 6Z", kota.tidy("m1.2345-4L1e-5,.5 2 3c1 2 3 4 5 6Z"))
        # After a small m the pairs that follow are relative too.
        self.assertEqual("M1 2l3 4 5 6", kota.tidy("m1 2 3 4 5 6"))
        self.assertEqual("a4 4 0 0 1 8 0", kota.tidy("M0 0a4,4 0 0 1 8 0")[4:])
        for wrong in ("", "L1 2", "M", "M1", "M1 2L", "M1 2L3", "M1 2X3", "M1 2Z5", "M1 2;L3 4", "1 2"):
            self.assertIsNone(kota.tidy(wrong), wrong)

    def test_a_drawing_the_app_cannot_show_is_explained(self):
        self.fill()
        fill = f'fill="{kota.COLORS["tinta"][1]}"'
        cases = {
            '<path d="M1 2Z" fill="#123456"/>': "warna #123456 bukan salah satu dari lima warnanya",
            f'<path d="M1" {fill}/>': "path 'M1' tidak bisa dibaca",
            f'<text {fill}>10%</text>': "<text> tidak bisa dipakai, ubah dulu jadi path",
            f'<g transform="scale(2)"><path d="M1 2Z" {fill}/></g>': "transform tidak bisa dipakai, ubah dulu jadi path biasa",
            f'<rect x="1" y="2" width="3" height="4" rx="1" {fill}/>': "sudut bulat di <rect> tidak bisa dipakai, ubah dulu jadi path",
            '<path d="M1 2Z"/>': "bentuk tanpa warna (fill atau stroke)",
            "": "tidak ada bentuk di dalamnya",
        }
        for shape, problem in cases.items():
            with self.subTest(shape), self.assertRaises(event.Problems) as raised:
                self.shapes(shape)
            self.assertEqual([f"solo: [gombel] gombel.svg: {problem}"], raised.exception.args[0])
        with self.assertRaises(event.Problems) as raised:
            self.shapes(f'<path d="M1 2Z" {fill}/>', box="0 0 24 24")
        self.assertEqual(['solo: [gombel] gombel.svg: ukurannya harus 100x100 (viewBox="0 0 100 100")'], raised.exception.args[0])

    def test_the_preview_shows_every_spot_twice(self):
        self.fill()

        page = kota.preview(kota.collect(self.source))

        self.assertEqual(4, page.count("<svg"))
        self.assertIn("Tanjakan Gombel", page)
        # Its own colour once: the other drawing is as it looks before a rider has it.
        self.assertEqual(1, page.count("#102030"))


class SourcesTest(unittest.TestCase):
    """The cities of the project itself."""

    def test_the_list_for_the_site_is_made_from_what_is_in_the_folders(self):
        with mock.patch.object(kota, "find", side_effect=AssertionError("jalan.json is not complete")):
            cities = kota.collect(kota.SOURCE)

        self.assertEqual(kota.list_text(cities), (kota.OUT / "cities.json").read_text(encoding="utf-8"), "run scripts/kota.py buat")


if __name__ == "__main__":
    unittest.main()
