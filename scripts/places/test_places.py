"""Tests for places.py. Run from the repo root: python3 -m unittest scripts/places/test_places.py"""

import importlib.util
import math
import sys
import tempfile
import unittest
import zlib
from importlib.machinery import SourceFileLoader
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))

from places import (  # noqa: E402
    Place,
    _bytes_field,
    _number_field,
    classify,
    clean_name,
    encode_tile,
    is_same,
    make_place,
    merge,
    normalize,
    overture_category,
    tile_of,
)

LON, LAT = 106.8, -6.2
METRES_PER_DEGREE = 111_320


def place(name, kind="other", m=0, confidence=None, tier=3, rank=5):
    """A place [m] metres east of the test origin. No confidence = from OpenStreetMap."""
    lon = LON + m / (METRES_PER_DEGREE * math.cos(math.radians(LAT)))
    return Place(name, kind, tier, rank, lon, LAT, confidence)


def same(a, b, kind="other", m=0):
    """Is an OpenStreetMap place [a] the same as an Overture place [b], [m] metres away?"""
    return is_same(place(a, kind), place(b, kind, m, confidence=0.9))


def indomaret(m, confidence=None):
    return place("Indomaret", "shop", m, confidence, tier=1, rank=2)


def cafe(confidence, name="Kopi Kita", m=0):
    return place(name, "food", m, confidence, tier=2, rank=4)


def bike(confidence, name="Aina Bike", m=0):
    return place(name, "bike", m, confidence, tier=1, rank=0)


def load_build_places():
    loader = SourceFileLoader("build_places", str(Path(__file__).resolve().parent / "build-places"))
    module = importlib.util.module_from_spec(importlib.util.spec_from_loader(loader.name, loader))
    loader.exec_module(module)
    return module


def varint(data, at):
    value = shift = 0
    while True:
        byte = data[at]
        at += 1
        value |= (byte & 127) << shift
        shift += 7
        if byte < 128:
            return value, at


def fields(data):
    at = 0
    while at < len(data):
        key, at = varint(data, at)
        value, at = varint(data, at)
        if key & 7 == 2:
            value, at = data[at : at + value], at + value
        yield key >> 3, value


def packed(data):
    at, values = 0, []
    while at < len(data):
        value, at = varint(data, at)
        values.append(value)
    return values


def decode_tile(data):
    """{layer: [({attribute: value}, x, y)]} of a vector tile that holds only points."""
    layers = {}
    for _, layer in fields(data):
        name, keys, values, features = None, [], [], []
        for field, value in fields(layer):
            if field == 1:
                name = value.decode()
            elif field == 2:
                features.append(dict(fields(value)))
            elif field == 3:
                keys.append(value.decode())
            elif field == 4:
                kind, content = next(fields(value))
                values.append(content.decode() if kind == 1 else content)
        layers[name] = []
        for feature in features:
            tags = packed(feature[2])
            _, x, y = packed(feature[4])
            attributes = {keys[k]: values[v] for k, v in zip(tags[::2], tags[1::2])}
            layers[name].append((attributes, (x >> 1) ^ -(x & 1), (y >> 1) ^ -(y & 1)))
    return layers


class NameTest(unittest.TestCase):
    def test_normalize(self):
        self.assertEqual("nurul iman", normalize("  NURUL-Iman "))
        self.assertEqual("mcdonalds", normalize("McDonald's"))
        self.assertEqual("cafe milano", normalize("Cafè Milano"))
        self.assertEqual(normalize("Gereja St. Paulus"), normalize("Gereja Santo Paulus"))
        self.assertEqual("maju jaya", normalize("PT. Maju Jaya"))

    def test_normalize_keeps_a_name_of_only_generic_words(self):
        self.assertEqual("the", normalize("The"))

    def test_clean_name(self):
        self.assertEqual("Warung Bu Siti", clean_name(" Warung\n Bu\u202e\x00  Siti\u200b "))
        self.assertEqual("", clean_name("-- ★ --"))
        self.assertEqual("", clean_name(None))
        self.assertEqual(60, len(clean_name("a" * 200)))
        self.assertEqual("مسجد", clean_name("مسجد"))


class ClassifyTest(unittest.TestCase):
    def test_bicycle_shops_come_first(self):
        self.assertEqual((1, 0, "bike"), classify("overture", "bike_store", "Aina Bike"))
        self.assertEqual((1, 0, "bike"), classify("overture", "bike_repair_maintenance", "Bengkel Sepeda Budi"))
        self.assertEqual((1, 0, "bike"), classify("osm", {"shop": "bicycle"}, "Rodalink"))
        self.assertEqual((1, 0, "bike"), classify("osm", {"amenity": "bicycle_repair_station"}, "Bengkel Ipul"))
        both = {"shop": "motorcycle_repair", "amenity": "bicycle_repair_station"}
        self.assertEqual((1, 0, "bike"), classify("osm", both, "Bengkel Ipul"))

    def test_overture_bike_store_that_sells_motorcycles_is_repair(self):
        for name in ("PAL Motor", "Dunia Sepeda Motor", "Planet Ban", "Benteng Motor Motorcycle Wash"):
            self.assertEqual((1, 1, "repair"), classify("overture", "bike_store", name), name)
        for name in ("Bengkel Sepeda Tambal Ban", "Motor Bike Colony", "Euro Cycle Ban", "Bandung Sepeda"):
            self.assertEqual((1, 0, "bike"), classify("overture", "bike_store", name), name)

    def test_repair(self):
        self.assertEqual((1, 1, "repair"), classify("osm", {}, "Tambal Ban Pak Jo"))
        self.assertEqual((1, 1, "repair"), classify("overture", "park", "Tambal Ban Ucok"))
        self.assertEqual((1, 1, "repair"), classify("osm", {"shop": "tyres"}, "Bina"))
        self.assertEqual((1, 1, "repair"), classify("osm", {"amenity": "compressed_air"}, "Angin"))
        self.assertEqual((1, 1, "repair"), classify("overture", "tire_dealer_and_repair", "Bina"))
        self.assertEqual((1, 3, "car_repair"), classify("osm", {"shop": "car_repair"}, "Bengkel Lia"))

    def test_bicycle_shop_by_name(self):
        for name in (
            "Bengkel Sepeda Wira",
            "Toko dan Bengkel Sepeda A Chian",
            "Toko Aneka Sepeda",
            "Servis Sepeda Pak Budi",
            "Sepeda Jaya Store",
            "SerbaSepeda",
            "Kindah Bike shop",
            "Ucrit-Bike-Shop New",
            "Bengkel sepeda Bikeshop Alifabike",
            "Rodalink Depok",
            "Build A Bike Kelapa Gading",
        ):
            self.assertEqual((1, 0, "bike"), classify("overture", "real_estate_service", name), name)
            self.assertEqual((1, 0, "bike"), classify("osm", {"shop": "kiosk"}, name), name)

    def test_not_a_bicycle_shop_by_name(self):
        for name in (
            "Taman Sepeda Polygon",
            "Parkir Sepeda FX",
            "Parkiran Toko Sepeda",
            "Rental Sepeda",
            "Sewa dan Service Sepeda",
            "Toko Sepeda Listrik Jaya",
            "Big Bike Shop",
            "Bike Shop Coffee",
            "Veloka Bike Park",
            "Sekolah Sepeda Toko Ilmu",
            "Rumah Makan Sepeda",
            "Honda Dealer Sepeda Motor",
            "Warung Depan Bengkel Sepeda",
            "Decathlon",
        ):
            self.assertEqual((3, 5, "other"), classify("overture", "shopping", name), name)

    def test_motorcycle_workshop_by_name(self):
        for name in ("Bengkel Motor Fajar", "Bengkel Sepeda Motor Apang", "Servis Motor Jaya", "Honda AHASS 1234"):
            self.assertEqual((1, 1, "repair"), classify("osm", {"shop": "car_repair"}, name), name)
            self.assertEqual((1, 1, "repair"), classify("overture", "auto_dealer", name), name)
            self.assertEqual((1, 1, "repair"), classify("osm", {"amenity": "bicycle_repair_station"}, name), name)

    def test_motorcycle_workshop_with_a_name_in_between(self):
        for name in (
            "Bengkel Adi Motor",
            "Bengkel Suba Motor",
            "Bengkel Yamaha Andalan Motor",
            "Bengkel Resmi Motor Berdikari Motor",
            "Bengkel Kawasaki Udin Motor",
            "Bengkel CPM CONDET PRATAMA MOTOR",
            'Bengkel "AMANAH MOTOR"',
            "Bengkel Taman Sari Motor",
            "service yamaha sriwijaya motor",
        ):
            self.assertEqual((1, 1, "repair"), classify("osm", {"shop": "motorcycle"}, name), name)
            self.assertEqual((1, 1, "repair"), classify("osm", {"shop": "car_repair"}, name), name)
            self.assertEqual((1, 1, "repair"), classify("overture", "automotive_repair", name), name)

    def test_car_and_body_workshops_called_motor_keep_their_category(self):
        for name in (
            "Bengkel Mobil Cahaya Mandiri Motor",
            "Bengkel Truk dan Mobil JayaPerkasaMotor",
            "Bengkel Body Repair Panca Motor",
            "Bengkel Bodi Panca Motor",
            "Bengkel Ketok Magic Berkah Motor 3",
            "Bengkel Cat Swb Motor",
            "Bengkel Las Setia Motor",
            "Bengkel Dinamo Listrik Jaya Motor",
            "Bengkel Ac Hagi Motor",
            "Bengkel Giri Motor Power Steering",
            "Castrol Auto Service Dima Motor",
            "Bengkel Depan Mitsubishi Motor",
        ):
            self.assertEqual((1, 3, "car_repair"), classify("osm", {"shop": "car_repair"}, name), name)

    def test_tyre_repair_tagged_as_a_bicycle_shop(self):
        self.assertEqual((1, 1, "repair"), classify("osm", {"shop": "bicycle"}, "Tambal Ban Berkah Jaya"))
        self.assertEqual((1, 1, "repair"), classify("osm", {"amenity": "bicycle_repair_station"}, "Tambal Ban Jo"))
        for tags in ({"shop": "bicycle"}, {"shop": "motorcycle_repair"}):
            self.assertEqual((1, 0, "bike"), classify("osm", tags, "Bengkel Sepeda & Tambal Ban"))

    def test_a_landmark_after_the_workshop_does_not_matter(self):
        for name in ("Toko Sepeda Samping Pasar", "Toko Sepeda Taman Sari", "Bengkel Sepeda Depan Tambal Ban"):
            self.assertEqual((1, 0, "bike"), classify("overture", "shopping", name), name)
        for name in ("Bengkel Motor Depan SMA 1", "Bengkel Adi Motor Samping Pasar", "Tambal Ban deket PLN"):
            self.assertEqual((1, 1, "repair"), classify("overture", "shopping", name), name)

    def test_a_place_near_a_workshop_is_not_the_workshop(self):
        for name in (
            "Taman Sepeda",
            "Warung Depan Tambal Ban Jo",
            "Halte Tambal Ban",
            "Toko Samping Bengkel Sepeda",
            "Service HP Samping Bengkel Motor",
            "Pecel Lele dekat Bengkel Indra Motor",
        ):
            self.assertEqual((3, 5, "other"), classify("overture", "shopping", name), name)
        self.assertIsNone(classify("osm", {}, "Halte Tambal Ban"))

    def test_closed_workshop(self):
        for tags in (
            {"shop": "vacant"},
            {"shop": "disused"},
            {"shop": "no"},
            {"disused:shop": "bicycle"},
            {"abandoned:shop": "motorcycle_repair"},
            {"shop": "bicycle", "disused": "yes"},
        ):
            for name in ("Tambal Ban Jo", "Bengkel Sepeda Jo", "Bengkel Jo Motor"):
                self.assertIsNone(classify("osm", tags, name), (tags, name))

    def test_partly_closed_is_still_a_place(self):
        self.assertEqual((1, 2, "fuel"), classify("osm", {"amenity": "fuel", "shop": "no"}, "SPBU"))
        self.assertEqual((1, 0, "bike"), classify("osm", {"shop": "bicycle", "disused:shop": "yes"}, "Jo"))
        self.assertEqual((3, 5, "other"), classify("osm", {"historic": "ruins", "abandoned": "yes"}, "Benteng"))

    def test_not_a_motorcycle_workshop_by_name(self):
        for name in ("Bengkel Mobil Doctor Motor", "Kios Motor Honda", "Pecel Lele dekat Bengkel Motor Indra"):
            self.assertEqual((3, 5, "other"), classify("overture", "shopping", name), name)
        self.assertEqual((3, 5, "other"), classify("overture", None, "Servis Motor Listrik"))
        self.assertEqual((3, 5, "other"), classify("osm", {"amenity": "motorcycle_parking"}, "Parkir Bengkel Motor"))

    def test_workshop_by_name_gets_the_lower_confidence_limit(self):
        shop = make_place("overture", "shopping", "Toko Sepeda Mentari", LON, LAT, 0.65)
        self.assertEqual([shop], merge(osm=[], overture=[shop]))

    def test_worship(self):
        def osm(religion, name="X"):
            tags = {"amenity": "place_of_worship"}
            return classify("osm", dict(tags, religion=religion) if religion else tags, name)

        self.assertEqual((1, 2, "worship_muslim"), osm("muslim"))
        self.assertEqual((1, 2, "worship_christian"), osm("christian"))
        self.assertEqual((1, 2, "worship_other"), osm("hindu"))
        self.assertEqual((1, 2, "worship_muslim"), osm(None, "Musholla Al Ikhlas"))
        self.assertEqual((1, 2, "worship_christian"), osm(None, "Gereja Toraja"))
        self.assertEqual((1, 2, "worship_muslim"), classify("overture", "muslim_place_of_worship", "X"))
        self.assertEqual((1, 2, "worship_other"), classify("overture", "hindu_place_of_worship", "Pura"))

    def test_minimarket_brand_with_a_vague_category(self):
        self.assertEqual((1, 2, "shop"), classify("overture", "shopping", "Alfamart Kedaung Raya"))
        self.assertEqual((2, 4, "money"), classify("overture", "atm", "Indomaret Kemang ATM"))

    def test_other_tiers(self):
        self.assertEqual((1, 2, "fuel"), classify("osm", {"amenity": "fuel", "shop": "convenience"}, "SPBU"))
        self.assertEqual((2, 4, "food"), classify("overture", "cafe", "Kopi"))
        self.assertEqual((2, 4, "other"), classify("osm", {"railway": "station"}, "Gambir"))
        self.assertEqual((3, 5, "other"), classify("osm", {"shop": "clothes"}, "Baju"))
        self.assertEqual((3, 5, "other"), classify("overture", None, "Entah"))

    def test_not_a_place(self):
        self.assertIsNone(classify("osm", {"barrier": "gate"}, "Gerbang A"))
        self.assertIsNone(classify("osm", {"barrier": "gate", "tourism": "information"}, "Gerbang A"))
        self.assertIsNone(classify("osm", {"railway": "rail"}, "Jalur Bogor"))
        self.assertIsNone(classify("osm", {"aeroway": "gate"}, "A1"))
        self.assertIsNone(classify("osm", {"shop": "vacant"}, "Ruko"))
        self.assertIsNone(classify("overture", "hotel", "Gerbang Tol Rawamangun"))
        self.assertIsNotNone(classify("osm", {"barrier": "wall", "amenity": "school"}, "SDN 1"))

    def test_overture_category_prefers_the_detailed_one_it_knows(self):
        self.assertEqual("bike_store", overture_category("bike_store", "sporting_goods_store"))
        self.assertEqual("restaurant", overture_category("sundanese_restaurant", "restaurant"))
        self.assertIsNone(overture_category(None, None))

    def test_make_place(self):
        self.assertEqual(
            Place("Aina Bike", "bike", 1, 0, LON, LAT, 0.7),
            make_place("overture", "bike_store", " Aina  Bike", LON, LAT, 0.7),
        )
        self.assertIsNone(make_place("osm", {"shop": "bicycle"}, "---", LON, LAT))

    def test_the_whole_name_counts_even_when_it_is_shown_shortened(self):
        name = "PT Wonojaya Makmur (Bengkel Garuda Jaya Motor - Authorized Mobil Suzuki)"
        place = make_place("overture", "automotive_repair", name, LON, LAT, 0.9)
        self.assertEqual((name[:60], "car_repair"), (place.name, place.kind))


class SameTest(unittest.TestCase):
    def test_same(self):
        self.assertTrue(same("KFC", "KFC Blok M", kind="food", m=50))
        self.assertTrue(
            same("Gereja Katolik Santo Bartolomeus", "Gereja Katolik St. Bartolomeus", kind="worship_christian", m=80),
        )
        self.assertTrue(same("Kopi Kita", "KOPI KITA", kind="food", m=149))
        self.assertTrue(same("Kopi Kita", "Warung Kopi Kita Kemang", kind="food", m=99))

    def test_not_same(self):
        self.assertFalse(same("Rawamangun", "SCT Rawamangun Jakarta Timur", kind="other", m=30))
        self.assertFalse(same("Kebayoran", "Ken Sogil Kebayoran", kind="food", m=30))
        self.assertFalse(same("Kopi Kita", "Kopi Kita", kind="food", m=151))
        self.assertFalse(same("Kopi Kita", "Warung Kopi Kita Kemang", kind="food", m=101))
        self.assertFalse(same("KFC", "KFC Blok M", kind="food", m=61))

    def test_similar_names_need_the_same_kind(self):
        a, b = place("Kopi Kita", "food"), place("Kopi Kita Kemang", "lodging", 10, 0.9)
        self.assertFalse(is_same(a, b))

    def test_different_numbers_are_different_places(self):
        self.assertFalse(same("SD Negeri Menteng 01", "SD Negeri Menteng 02", kind="school", m=30))
        self.assertTrue(same("SDN Menteng 1", "SDN Menteng 01", kind="school", m=30))


    def test_a_shop_inside_a_named_building_is_not_the_building(self):
        self.assertFalse(same("Lokasari Square", "Watsons Lokasari Square", m=28))
        self.assertFalse(same("Living World Alam Sutera", "Skechers Living World Alam Sutera", m=39))
        self.assertFalse(same("Summarecon Mall Serpong", "Kaizen Summarecon Mall Serpong", m=42))
        self.assertTrue(same("Dian Harapan", "Rumah Sakit Dian Harapan", kind="health", m=46))
        self.assertTrue(same("Wisma Davinci Sabrina", "Davinci Sabrina", kind="lodging", m=17))

    def test_one_different_word_is_a_different_place(self):
        self.assertFalse(same("PMI Kecamatan Pasar Kemis", "GSG Kecamatan Pasar Kemis", m=54))
        self.assertFalse(same("SMK Islam Wijaya Kusuma", "MIS Wijaya Kusuma", kind="school", m=72))
        self.assertFalse(same("SMP-SMA Perintis Nasional", "SMK Perintis Nasional", kind="school", m=43))
        self.assertFalse(same("SMA PGRI Jayapura", "SMA Korpri Jayapura", kind="school", m=73))
        self.assertTrue(same("Masjid Jami Atuttaqwa", "Masjid Jami' Atut Taqwa", kind="worship_muslim", m=4))
        self.assertTrue(same("Masjis Taqwa Hamadi", "Masjid Taqwa Hamadi", kind="worship_muslim", m=11))
        self.assertTrue(same("Masjid Al-Muchlisin", "Masjid Jami Al Muchlisin", kind="worship_muslim", m=17))

    def test_abbreviations(self):
        self.assertTrue(same("SMA Negeri 1 Numfor Barat", "SMA N 1, Numfor Barat", kind="school", m=11))
        self.assertTrue(same("SMAN 3 Nabire", "SMA Negeri 3 Nabire", kind="school", m=11))
        self.assertTrue(same("Hotel Menteng 2", "Hotel Menteng II", kind="lodging", m=31))
        self.assertTrue(same("RS Dian Harapan", "Rumah Sakit Dian Harapan", kind="health", m=120))


class MergeTest(unittest.TestCase):
    def test_nearby_branches_stay(self):
        self.assertEqual(2, len(merge(osm=[indomaret(0), indomaret(120)], overture=[])))

    def test_one_place_drawn_twice_in_osm(self):
        self.assertEqual(1, len(merge(osm=[indomaret(0), indomaret(39)], overture=[])))
        self.assertEqual(2, len(merge(osm=[place("KFC", "food"), place("KFC Blok M", "food", 5)], overture=[])))

    def test_confidence_limits(self):
        self.assertEqual([], merge(osm=[], overture=[cafe(confidence=0.79)]))
        self.assertEqual(1, len(merge(osm=[], overture=[cafe(confidence=0.8)])))
        self.assertEqual(1, len(merge(osm=[], overture=[bike(confidence=0.65)])))
        self.assertEqual([], merge(osm=[], overture=[bike(confidence=0.64)]))

    def test_osm_wins_then_the_highest_confidence(self):
        osm = cafe(None, "Kopi Kita")
        self.assertEqual([osm], merge(osm=[osm], overture=[cafe(0.99, "KOPI KITA", 20)]))
        best = cafe(0.95, "KOPI KITA", 20)
        self.assertEqual([best], merge(osm=[], overture=[cafe(0.85), best]))

    def test_every_duplicate_is_reported(self):
        osm, double = cafe(None), cafe(0.9, m=20)
        found = []
        merge([osm], [double], on_duplicate=lambda kept, dropped: found.append((kept, dropped)))
        self.assertEqual([(osm, double)], found)


class TileTest(unittest.TestCase):
    def test_one_layer_with_the_most_important_place_first(self):
        shop, cafe_place, workshop = indomaret(5), cafe(0.9, "Kopi é 味", 10), bike(0.7, m=15)
        layers = decode_tile(encode_tile([cafe_place, shop, workshop]))
        self.assertEqual({"places"}, set(layers))
        self.assertEqual(
            [
                {"name": "Aina Bike", "kind": "bike", "rank": 0},
                {"name": "Indomaret", "kind": "shop", "rank": 2},
                {"name": "Kopi é 味", "kind": "food", "rank": 4},
            ],
            [attributes for attributes, _, _ in layers["places"]],
        )

    def test_position(self):
        point = place("X")
        _, x, y = decode_tile(encode_tile([point]))["places"][0]
        tile_x, tile_y = tile_of(point)
        lon = (tile_x + x / 4096) / 2**14 * 360 - 180
        lat = math.degrees(math.atan(math.sinh(math.pi * (1 - 2 * (tile_y + y / 4096) / 2**14))))
        self.assertAlmostEqual(LON, lon, delta=1e-5)
        self.assertAlmostEqual(LAT, lat, delta=1e-5)


class DownloadTest(unittest.TestCase):
    def test_duckdb_extensions_are_pinned_and_come_over_https(self):
        self.assertEqual(
            "https://extensions.duckdb.org/v1.4.5/osx_arm64/spatial.duckdb_extension.gz",
            load_build_places().extension_url("spatial", "v1.4.5", "osx_arm64"),
        )


class BuildTest(unittest.TestCase):
    def setUp(self):
        self.build = load_build_places()
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.raw = Path(folder.name)

    def write_osm(self, timestamp, compress=True):
        """The first block of an OpenStreetMap extract, as in the OSM PBF format."""
        header = _bytes_field(4, b"OsmSchema-V0.6") + (_number_field(32, timestamp) if timestamp else b"")
        packed = _number_field(2, len(header)) + _bytes_field(3, zlib.compress(header))
        blob = packed if compress else _bytes_field(1, header)
        block = _bytes_field(1, b"OSMHeader") + _number_field(3, len(blob))
        target = self.raw / "indonesia-latest.osm.pbf"
        target.write_bytes(len(block).to_bytes(4, "big") + block + blob + b"the rest")
        return target

    def test_a_province_without_places_is_an_error(self):
        target = self.raw / "places-x.pmtiles"
        with self.assertRaisesRegex(SystemExit, "places-x.*no places"):
            self.build.write_pmtiles(target, "places-x", [106, -7, 107, -6], [])
        self.assertFalse(target.exists())

    def test_only_needs_a_province(self):
        run = mock.Mock()
        with mock.patch.object(self.build, "build", run), mock.patch("sys.stderr"):
            for arguments, is_valid in ((["--only"], False), (["--only", "papua"], True), ([], True)):
                run.reset_mock()
                with mock.patch.object(sys, "argv", ["build-places", "build", *arguments]):
                    if is_valid:
                        self.build.main()
                    else:
                        self.assertRaises(SystemExit, self.build.main)
                self.assertEqual(is_valid, run.called, arguments)

    def test_the_snapshot_date_is_read_from_the_file(self):
        for compress in (True, False):
            self.assertEqual("2026-12-25T20:21:02Z", self.build.osm_snapshot(self.write_osm(1798230062, compress)))
        with self.assertRaisesRegex(SystemExit, "snapshot date"):
            self.build.osm_snapshot(self.write_osm(None))

    def test_a_database_of_another_snapshot_is_not_used(self):
        read = []

        def connect(path, _):
            path.write_text("database")
            return mock.Mock()

        with mock.patch.multiple(
            self.build,
            connect=connect,
            load_extension=mock.Mock(),
            extract_points=lambda *_: read.append(1),
        ):
            self.write_osm(1798230062)
            (self.raw / "osm.duckdb").write_text("of an unknown snapshot")
            first, snapshot = self.build.extract_osm(self.raw)
            self.assertEqual(("2026-12-25T20:21:02Z", 1), (snapshot, len(read)))
            self.assertEqual((first, snapshot), self.build.extract_osm(self.raw))
            self.assertEqual(1, len(read))
            self.write_osm(1798230062 + 86_400)
            second, snapshot = self.build.extract_osm(self.raw)
        self.assertEqual(("2026-12-26T20:21:02Z", 2), (snapshot, len(read)))
        self.assertNotEqual(first, second)


@unittest.skipUnless(importlib.util.find_spec("duckdb"), "needs DuckDB (see README.md)")
class ExtractTest(unittest.TestCase):
    """The points of nodes, buildings and relations, from a small table shaped like DuckDB's ST_ReadOSM."""

    def points(self, *elements):
        import duckdb

        connection = duckdb.connect()
        connection.execute(
            "CREATE TABLE elements (kind VARCHAR, id BIGINT, tags MAP(VARCHAR, VARCHAR), lon DOUBLE, lat DOUBLE, "
            "refs BIGINT[], ref_types VARCHAR[], ref_roles VARCHAR[])",
        )
        square = [(1, 0, 0), (2, 2, 0), (3, 2, 2), (4, 0, 2), (5, 10, 10), (6, 12, 10), (7, 12, 12), (8, 10, 12)]
        elements += tuple(("node", node, None, lon, lat, None, None, None) for node, lon, lat in square)
        connection.executemany("INSERT INTO elements VALUES (?, ?, ?, ?, ?, ?, ?, ?)", elements)
        load_build_places().extract_points(connection, "elements")
        rows = connection.execute("SELECT tags['name'], lon, lat FROM osm ORDER BY 1, 2").fetchall()
        return [tuple(row) for row in rows]

    @staticmethod
    def way(way, refs, **tags):
        return "way", way, tags or None, None, None, refs, None, None

    @staticmethod
    def relation(members, **tags):
        refs, roles = zip(*members)
        return "relation", 1, tags, None, None, list(refs), ["way"] * len(refs), list(roles)

    def test_node_and_building(self):
        cafe_node = ("node", 9, {"name": "A", "amenity": "cafe"}, 5.0, 6.0, None, None, None)
        school = self.way(20, [1, 2, 3, 4, 1], name="B", amenity="school")
        road = self.way(21, [1, 2], name="C", highway="service")
        self.assertEqual([("A", 5, 6), ("B", 1, 1)], self.points(cafe_node, school, road))

    def test_relation_is_the_average_of_its_outer_corners(self):
        campus = self.relation([(20, "outer"), (21, "outer"), (22, "inner")], name="Kampus", amenity="university")
        # The outline is split over two ways; the corners they share count once.
        ways = self.way(20, [1, 2, 3]), self.way(21, [3, 4, 1]), self.way(22, [5, 6, 7, 5])
        self.assertEqual([("Kampus", 1, 1)], self.points(campus, *ways))

    def test_relation_and_its_outline_with_the_same_name_are_one_place(self):
        campus = self.relation([(20, "outer"), (21, "outer")], name="Kampus", amenity="university")
        same_name = self.way(20, [1, 2, 3, 4, 1], name="KAMPUS ", amenity="university")
        other_name = self.way(21, [5, 6, 7, 8, 5], name="Kampus B", amenity="university")
        self.assertEqual([("Kampus", 6, 6), ("Kampus B", 11, 11)], self.points(campus, same_name, other_name))

    def test_workshop_without_a_place_tag(self):
        workshop = self.way(20, [1, 2, 3, 4, 1], name="Bengkel Sepeda Jo", building="yes")
        stop = ("node", 9, {"name": "Toko Sepeda", "highway": "bus_stop"}, 5.0, 6.0, None, None, None)
        self.assertEqual([("Bengkel Sepeda Jo", 1, 1)], self.points(workshop, stop))


class ReleaseNotesTest(unittest.TestCase):
    """The files travel with what their licenses ask for."""

    def setUp(self):
        self.module = load_build_places()
        self.notes = self.module.release_notes()

    def test_names_every_source_with_its_license(self):
        for text in (
            self.module.ATTRIBUTION,
            "offered under the ODbL 1.0",
            "https://opendatacommons.org/licenses/odbl/1-0/",
            "https://cdla.dev/permissive-2-0/",
            "https://www.apache.org/licenses/LICENSE-2.0",
            "https://creativecommons.org/publicdomain/zero/1.0/",
        ):
            self.assertIn(text, self.notes)

    def test_overture_sources_are_those_of_the_app(self):
        listed = self.module.LICENSE_TEXTS.read_text()
        for name in "Overture, Meta, Microsoft, Uberall, PinMeTo, RenderSEO, DAC, OpenTravel Alliance", "AllThePlaces":
            self.assertIn(name, listed)
            self.assertIn(name, self.notes)

    def test_holds_the_whole_notice_and_agreement(self):
        texts = self.module.LICENSE_TEXTS.read_text()
        self.assertTrue(self.notes.endswith(texts[texts.index("NOTICE of Foursquare"):]))
        self.assertIn("Foursquare Labs, Inc. All rights reserved.", self.notes)
        self.assertIn("Community Data License Agreement - Permissive - Version 2.0", self.notes)
        self.assertIn('5.4. "Results" means', self.notes)

    def test_fits_a_github_release(self):
        self.assertLess(len(self.notes), 125_000)


if __name__ == "__main__":
    unittest.main()
