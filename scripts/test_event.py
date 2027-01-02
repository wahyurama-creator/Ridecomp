"""Test event.py. Jalankan: python3 scripts/test_event.py (hanya di Mac, butuh cwebp)"""
import configparser
import datetime
import hashlib
import json
import pathlib
import random
import struct
import tempfile
import unittest
import zlib

import event

TODAY = datetime.date(2027, 8, 5)
VALUES = {
    "event": {"mulai": "2027-08-01", "selesai": "2027-08-17", "tantangan": "total_km", "target": "78", "tagar": "#RideCompMerdeka"},
    "nama": {"id": "Kemerdekaan", "en": "Independence"},
    "judul": {"id": "HUT RI ke-82", "en": "Indonesia's 82nd birthday"},
    "penjelasan": {"id": "Kumpulkan 78 km, 100 % di jalan.", "en": "Collect 78 km."},
    "badge": {"id": "78 km Merdeka", "en": "78 km of freedom"},
    "judul kartu": {"id": "Gowes Merdeka", "en": "Freedom ride"},
    "warna": {"judul": "#FFFFFF", "aksen": "#FFDF8A", "redup": "#C9BDEB"},
}


def png(path, width, height, seed, noise=0):
    rows = random.Random(seed)
    color = bytes(rows.randrange(200) for _ in range(3))
    line = lambda: b"\0" + (rows.randbytes(width * 3) if noise else color * width)
    chunk = lambda kind, data: struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    path.write_bytes(
        b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(b"".join(line() for _ in range(height)), 1)) + chunk(b"IEND", b"")
    )


class EventTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.source = pathlib.Path(temp.name)
        self.folder = self.source / "merdeka-2027"
        event.new(self.folder)

    def fill(self, **changes):
        ini = configparser.ConfigParser(interpolation=None)
        ini.read_dict(VALUES)
        ini["event"].update(changes)
        with (self.folder / "isi.ini").open("w", encoding="utf-8") as file:
            ini.write(file)

    def images(self):
        for seed, (name, size) in enumerate({"story": (540, 960), "kotak": (1080, 1080), "banner": (1080, 450), "badge": (512, 512)}.items()):
            png(self.folder / f"{name}.png", *size, seed)

    def problems(self):
        with self.assertRaises(event.Problems) as raised:
            event.collect(self.source, TODAY)
        return raised.exception.args[0]

    def test_an_empty_template_names_every_line_to_fill_in(self):
        problems = self.problems()

        self.assertIn("merdeka-2027: [event] mulai belum diisi", problems)
        self.assertIn("merdeka-2027: [badge] en belum diisi", problems)
        self.assertIn("merdeka-2027: gambar badge belum ada (badge.png, .jpg, atau .webp)", problems)
        # 5 + 5 x 2 + 3 lines and 4 images; the sentence on the card may stay empty.
        self.assertEqual(22, len(problems))

    def test_a_filled_in_template_becomes_the_list_of_the_app(self):
        self.fill()
        self.images()

        events, files = event.collect(self.source, TODAY)

        made = events[0]
        self.assertEqual(("merdeka-2027", "2027-08-01", "2027-08-17"), (made["id"], made["start"], made["end"]))
        self.assertEqual({"kind": "total_km", "target": 78}, made["challenge"])
        self.assertEqual({"id": "Kumpulkan 78 km, 100 % di jalan.", "en": "Collect 78 km."}, made["description"])
        self.assertNotIn("cardSubtitle", made)
        self.assertEqual({"story", "square", "banner", "badge"}, set(made["images"]))
        for image in made["images"].values():
            self.assertEqual(image["sha256"], hashlib.sha256(files[image["file"]]).hexdigest())
            # A changed image gets another name, so no cache of the site can mix them up.
            self.assertIn(image["sha256"][:8], image["file"])
        json.dumps(events)

    def test_an_event_that_ended_more_than_a_week_ago_is_left_out(self):
        self.fill(selesai="2027-08-10")
        self.images()

        self.assertEqual(1, len(event.collect(self.source, datetime.date(2027, 8, 17))[0]))
        self.assertEqual(([], {}), event.collect(self.source, datetime.date(2027, 8, 18)))

    def test_wrong_values_are_explained(self):
        self.fill(mulai="1 Agustus", tantangan="tercepat", target="78 km")
        self.images()
        png(self.folder / "banner.png", 1080, 608, 9)

        self.assertEqual([
            "merdeka-2027: [event] mulai harus seperti 2027-08-01",
            "merdeka-2027: [event] tantangan harus jumlah_ride, total_km, atau satu_ride_km",
            "merdeka-2027: [event] target harus angka saja",
            "merdeka-2027: banner.png berukuran 1080x608, harus 1080x450 atau kelipatannya",
        ], self.problems())

    def test_a_picture_that_stays_too_large_is_refused(self):
        self.fill()
        self.images()
        png(self.folder / "banner.png", 1080, 450, 3, noise=1)

        self.assertEqual(["merdeka-2027: banner.png terlalu rumit untuk 150 KB, sederhanakan gambarnya"], self.problems())

    def test_a_text_that_is_too_long_says_by_how_much(self):
        self.fill(tagar="RideComp")
        self.images()
        ini = self.folder / "isi.ini"
        ini.write_text(ini.read_text(encoding="utf-8").replace("Kemerdekaan", "Kemerdekaan Indonesia"), encoding="utf-8")

        self.assertEqual([
            "merdeka-2027: [nama] id 21 huruf, paling panjang 20",
            "merdeka-2027: [event] tagar harus # lalu 2 sampai 30 huruf atau angka",
        ], self.problems())

    def test_what_the_reader_of_the_app_refuses_is_shown_without_the_noise(self):
        output = (
            '<failure message="java.lang.AssertionError: expected:&lt;[]&gt; but was:&lt;[event 1: more than 60 days, '
            'a-1-story-11111111.webp belongs to no event, event 2: target is not 1 to 60]&gt;"\n'
        )

        self.assertEqual(["event 1: more than 60 days", "event 2: target is not 1 to 60"], event.refused(output))
        self.assertEqual(["Kunci tidak ada"], event.refused("Kunci tidak ada\n"))

    def test_what_is_refused_of_a_city_is_shown_one_by_one(self):
        output = (
            '<failure message="java.lang.AssertionError: expected:&lt;[]&gt; but was:&lt;[city 1: solo.gombel: a climb of 90 m, '
            'semarang.gombel: a ride down gets it]&gt;"\n'
        )

        self.assertEqual(["city 1: solo.gombel: a climb of 90 m", "semarang.gombel: a ride down gets it"], event.refused(output))

    def test_a_text_over_two_lines_is_refused(self):
        self.fill(tagar="#Ride\nComp")
        self.images()

        self.assertEqual(["merdeka-2027: [event] tagar harus # lalu 2 sampai 30 huruf atau angka"], self.problems())

    def test_an_event_that_is_there_is_not_overwritten(self):
        self.fill()
        with self.assertRaises(event.Problems):
            event.new(self.folder)
        with self.assertRaises(event.Problems):
            event.new(self.source / "Merdeka 2027")


if __name__ == "__main__":
    unittest.main()
