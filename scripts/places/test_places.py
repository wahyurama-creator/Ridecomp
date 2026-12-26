"""Tests for places.py. Run from the repo root: python3 -m unittest scripts/places/test_places.py"""

import math
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from places import (  # noqa: E402
    Place,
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
    def test_layers_attributes_and_order(self):
        shop, cafe_place, workshop = indomaret(5), cafe(0.9, "Kopi é 味", 10), bike(0.7, m=15)
        layers = decode_tile(encode_tile([shop, cafe_place, workshop]))
        self.assertEqual({"places_1", "places_2"}, set(layers))
        self.assertEqual(
            [{"name": "Aina Bike", "kind": "bike", "rank": 0}, {"name": "Indomaret", "kind": "shop", "rank": 2}],
            [attributes for attributes, _, _ in layers["places_1"]],
        )
        self.assertEqual({"name": "Kopi é 味", "kind": "food", "rank": 4}, layers["places_2"][0][0])

    def test_position(self):
        point = place("X")
        _, x, y = decode_tile(encode_tile([point]))["places_3"][0]
        tile_x, tile_y = tile_of(point)
        lon = (tile_x + x / 4096) / 2**14 * 360 - 180
        lat = math.degrees(math.atan(math.sinh(math.pi * (1 - 2 * (tile_y + y / 4096) / 2**14))))
        self.assertAlmostEqual(LON, lon, delta=1e-5)
        self.assertAlmostEqual(LAT, lat, delta=1e-5)


if __name__ == "__main__":
    unittest.main()
