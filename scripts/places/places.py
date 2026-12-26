"""Rules for RideComp's place files (T27.7): what a place is, which places are the same one, and the tile format.

Pure logic, standard library only, so its tests run without DuckDB. `build-places` reads the sources and writes the files.
"""

import math
import re
import unicodedata
from collections import defaultdict
from difflib import SequenceMatcher
from functools import lru_cache
from typing import NamedTuple, Optional

ZOOM = 14
LAYER = "places"  # The only layer of a tile; the app reads it by this name.
TILE_EXTENT = 4096
MAX_NAME_LENGTH = 60

# Overture places below these are dropped (DESIGN.md). Workshops matter most to a cyclist, so they get a lower limit.
MIN_CONFIDENCE = 0.8
MIN_CONFIDENCE_WORKSHOP = 0.65
WORKSHOP_KINDS = {"bike", "repair"}

SAME_NAME_M = 150
SAME_NAME_OSM_M = 40
SIMILAR_NAME_M = 100
FIRST_WORD_M = 60
MIN_SIMILARITY = 0.85
MIN_WORD_SIMILARITY = 0.7

EARTH_RADIUS_M = 6_371_000
# Grid cell for the duplicate search: just over SAME_NAME_M anywhere in Indonesia, so 3 × 3 cells are enough.
CELL_DEGREES = 0.0014


class Place(NamedTuple):
    name: str
    kind: str
    tier: int
    rank: int
    lon: float
    lat: float
    confidence: Optional[float] = None  # None: from OpenStreetMap


# (tier, rank, kind); a lower rank comes first in its tile, so its name wins there. The app uses the same numbers.
BIKE = (1, 0, "bike")
REPAIR = (1, 1, "repair")
SHOP = (1, 2, "shop")
WORSHIP_MUSLIM = (1, 2, "worship_muslim")
WORSHIP_CHRISTIAN = (1, 2, "worship_christian")
WORSHIP_OTHER = (1, 2, "worship_other")
FUEL = (1, 2, "fuel")
HEALTH = (1, 2, "health")
CAR_REPAIR = (1, 3, "car_repair")
FOOD = (2, 4, "food")
SCHOOL = (2, 4, "school")
LODGING = (2, 4, "lodging")
MONEY = (2, 4, "money")
PHARMACY = (2, 4, "health")
MARKET = (2, 4, "shop")
PARK = (2, 4, "park")
LANDMARK = (2, 4, "other")  # police, stations
OTHER = (3, 5, "other")

# OpenStreetMap: a named object with one of these keys is a place; values not listed in OSM_CLASSES are OTHER.
OSM_KEYS = ("amenity", "shop", "tourism", "leisure", "healthcare", "office", "historic", "railway", "aeroway")
OSM_CLASSES = {
    "amenity": {
        "bicycle_repair_station": BIKE,
        "compressed_air": REPAIR,
        "fuel": FUEL,
        "hospital": HEALTH,
        "clinic": HEALTH,
        "restaurant": FOOD,
        "cafe": FOOD,
        "fast_food": FOOD,
        "food_court": FOOD,
        "ice_cream": FOOD,
        "bar": FOOD,
        "pub": FOOD,
        "school": SCHOOL,
        "kindergarten": SCHOOL,
        "college": SCHOOL,
        "university": SCHOOL,
        "bank": MONEY,
        "atm": MONEY,
        "pharmacy": PHARMACY,
        "marketplace": MARKET,
        "police": LANDMARK,
        "bus_station": LANDMARK,
    },
    "shop": {
        "bicycle": BIKE,
        "motorcycle_repair": REPAIR,
        "tyres": REPAIR,
        "convenience": SHOP,
        "supermarket": SHOP,
        "car_repair": CAR_REPAIR,
        "bakery": FOOD,
        "coffee": FOOD,
    },
    "tourism": {
        "hotel": LODGING,
        "guest_house": LODGING,
        "hostel": LODGING,
        "motel": LODGING,
        "apartment": LODGING,
        "chalet": LODGING,
        "camp_site": LODGING,
    },
    "leisure": {"park": PARK, "garden": PARK, "nature_reserve": PARK},
    "healthcare": {"hospital": HEALTH, "clinic": HEALTH, "pharmacy": PHARMACY},
    "railway": {"station": LANDMARK, "halt": LANDMARK},
}
# Tracks, runways and platforms carry names too; only these are places.
OSM_ONLY_VALUES = {"railway": {"station", "halt"}, "aeroway": {"aerodrome", "terminal", "heliport", "helipad"}}
OSM_NOT_IN_USE = {"no", "vacant", "disused", "abandoned"}
OSM_CLOSED_KEYS = ("disused", "abandoned")
OSM_CLOSED_PREFIXES = ("disused:", "abandoned:", "demolished:", "razed:", "removed:", "was:")
OSM_GATES = {"gate", "lift_gate", "swing_gate", "sliding_gate", "entrance", "bollard", "toll_booth"}

# Overture: `taxonomy.primary`, or `basic_category` when the former is not listed here.
OVERTURE_CLASSES = {
    "bike_store": BIKE,
    "bike_repair_maintenance": BIKE,
    "motorcycle_repair": REPAIR,
    "tire_dealer_and_repair": REPAIR,
    "tire_shop": REPAIR,
    "convenience_store": SHOP,
    "grocery_store": SHOP,
    "muslim_place_of_worship": WORSHIP_MUSLIM,
    "christian_place_of_worship": WORSHIP_CHRISTIAN,
    "gas_station": FUEL,
    "fueling_station": FUEL,
    "hospital": HEALTH,
    "primary_care_or_general_clinic": HEALTH,
    "automotive_repair": CAR_REPAIR,
    "auto_body_shop": CAR_REPAIR,
    "auto_electrical_repair": CAR_REPAIR,
    "oil_change_station": CAR_REPAIR,
    "restaurant": FOOD,
    "coffee_shop": FOOD,
    "cafe": FOOD,
    "casual_eatery": FOOD,
    "fast_food_restaurant": FOOD,
    "food_truck_stand": FOOD,
    "food_court": FOOD,
    "food_and_drink": FOOD,
    "smoothie_juice_bar": FOOD,
    "non_alcoholic_beverage_venue": FOOD,
    "bakery": FOOD,
    "bar": FOOD,
    "place_of_learning": SCHOOL,
    "preschool": SCHOOL,
    "elementary_school": SCHOOL,
    "middle_school": SCHOOL,
    "high_school": SCHOOL,
    "college_university": SCHOOL,
    "hotel": LODGING,
    "lodging": LODGING,
    "private_lodging": LODGING,
    "bed_and_breakfast": LODGING,
    "inn": LODGING,
    "resort": LODGING,
    "campground": LODGING,
    "bank_or_credit_union": MONEY,
    "atm": MONEY,
    "pharmacy_and_drug_store": PHARMACY,
    "market": MARKET,
    "farmers_market": MARKET,
    "park": PARK,
    "national_park": PARK,
    "police_station": LANDMARK,
    "train_station": LANDMARK,
    "metro_station": LANDMARK,
    "light_rail_and_subway_station": LANDMARK,
    "bus_station": LANDMARK,
}
WORSHIP_SUFFIX = "place_of_worship"
RELIGIONS = {"muslim": WORSHIP_MUSLIM, "christian": WORSHIP_CHRISTIAN}

# Workshops matter most (DESIGN.md) and the sources often file them elsewhere, so a clear name beats the category.
WORKSHOP_NAME_HINT = re.compile(r"sepeda|bike|bicycle|roda ?link|bengkel|servi[cs]|ahass|tambal", re.I)
# "Warung Depan Bengkel Motor" is near a workshop, "Bengkel Motor Depan SMA 1" is one.
_NEAR = r"dek[ae]t|depan|samping|sebelah|seberang|belakang|halte|par[kc]ir"
NOT_BEFORE_WORKSHOP = re.compile(rf"\b(?:{_NEAR}|taman|sekolah|tour)", re.I)
_GAP = rf"(?:\W+(?!{_NEAR})\w+)"  # a word between the two parts of a workshop name
_SHOP = r"(?:bengkel|toko|servi[cs]e?|serba|pusat|kios)"
BICYCLE_SHOP_NAME = re.compile(
    rf"\b{_SHOP}(?:\W+(?!{_NEAR}|taman)\w+){{0,2}}?\W*sepeda|\bsepeda{_GAP}{{0,2}}?\W+(?:shop|store|toko)\b"
    r"|\bbike\W*(?:shop|store)\b|\bbicycle\W*(?:shop|store|repair|service)\b"
    r"|\broda ?link\b|\bbuild a bike\b",  # chains found in the data
    re.I,
)
NOT_BICYCLE_SHOP_NAME = re.compile(
    r"motor|listrik|electric|\be-?bike|big bike|dirt bike|\brent|sewa|parking|\bpark\b|track|wash|cuci|helm"
    r"|coffee|cafe|kopi",
    re.I,
)
MOTORCYCLE_WORKSHOP_NAME = re.compile(r"\b(?:bengkel|servi[cs]e?)\W+(?:sepeda\W+)?motor\b|\bahass\b", re.I)
NOT_MOTORCYCLE_WORKSHOP_NAME = re.compile(r"listrik", re.I)
# "Bengkel Adi Motor" is a motorcycle workshop unless the name says it is for cars or for something else.
NAMED_MOTOR_WORKSHOP = re.compile(rf"\b(?:bengkel|servi[cs]e?){_GAP}+?\W+motor\b", re.I)
NOT_NAMED_MOTOR_WORKSHOP = re.compile(
    r"mobil|\btru[ck]|\bauto\b|\bbod[iy]|\bketok|\bcat\b|\blas\b|listrik|\bdinamo|\bac\b|radiator|steering|kaki\W?kaki"
    r"|karoseri|\bkapal|\bdiesel|\bbubut|mitsubishi|toyota|daihatsu|nissan|datsun|isuzu|hyundai|wuling|volvo|\bford\b",
    re.I,
)
TYRE_REPAIR_NAME = re.compile(r"\btambal\s*ban\b", re.I)
MOTORCYCLE_NAME = re.compile(r"\bmotor|\bban\b", re.I)
BICYCLE_NAME = re.compile(r"\b(bikes?|bicycles?|cycles?)\b", re.I)
MUSLIM_NAME = re.compile(r"\b(mas?jid|mesjid|mush?oll?ah?|mushall?ah?|langgar|surau)\b", re.I)
CHRISTIAN_NAME = re.compile(r"\b(gereja|church|kapel|katedral)\b", re.I)
MINIMARKET_NAME = re.compile(r"^(indomaret|alfamart|alfamidi|alfa midi|circle ?k|family ?mart|lawson)\b", re.I)
GATE_NAME = re.compile(r"^(pintu|gerbang) (masuk|keluar|gerbang|toll?|samping|utama)\b", re.I)

# Words that say nothing about which place it is, and spellings of the same word.
GENERIC_WORDS = {"jl", "jalan", "cabang", "the", "pt", "cv", "tbk"}
SPELLINGS = {
    "st": "santo",
    "mesjid": "masjid",
    "musholla": "musala",
    "mushola": "musala",
    "musholah": "musala",
    "mushollah": "musala",
    "mushalla": "musala",
    "mushala": "musala",
    "musolla": "musala",
    "apotik": "apotek",
    "rs": "rumah sakit",
    "rm": "rumah makan",
    "n": "negeri",
    "sdn": "sd negeri",
    "smpn": "smp negeri",
    "sman": "sma negeri",
    "smkn": "smk negeri",
    "ii": "2",
    "iii": "3",
}
# Words that only name the type of place: "Dian Harapan" is "Rumah Sakit Dian Harapan", but
# "Lokasari Square" is not "Watsons Lokasari Square".
TYPE_WORDS = set(
    "apotek bank bengkel cafe depot gereja hotel kafe kantor kedai klinik kopi masjid jami musala pasar penginapan "
    "puskesmas restaurant resto restoran rumah makan sakit sekolah spbu taman toko warung wisma".split(),
)


def _readable(name):
    """[name] on one line without control characters. NFKC turns decorative letters into plain ones."""
    text = unicodedata.normalize("NFKC", name or "")
    text = "".join(" " if c.isspace() or unicodedata.category(c) == "Cc" else c for c in text)
    text = "".join(c for c in text if not unicodedata.category(c).startswith("C"))
    return " ".join(text.split())


def clean_name(name):
    """The name to show, or "" when it has no letter or digit."""
    text = _readable(name)[:MAX_NAME_LENGTH].rstrip()
    return text if any(c.isalnum() for c in text) else ""


@lru_cache(maxsize=None)
def normalize(name):
    """The name to compare: lower case, no accents or punctuation, one spelling, no generic words."""
    text = unicodedata.normalize("NFKD", name.lower())
    text = "".join(c for c in text if not unicodedata.combining(c))
    text = re.sub(r"['’‘`]", "", text)
    words = re.sub(r"[\W_]+", " ", text).split()
    words = [SPELLINGS.get(word, word.lstrip("0") or word) for word in words]
    return " ".join([word for word in words if word not in GENERIC_WORDS] or words)


def overture_category(primary, basic):
    return primary if primary in OVERTURE_CLASSES else basic


def _worship(religion, name):
    if religion:
        return RELIGIONS.get(religion, WORSHIP_OTHER)
    if MUSLIM_NAME.search(name):
        return WORSHIP_MUSLIM
    return WORSHIP_CHRISTIAN if CHRISTIAN_NAME.search(name) else WORSHIP_OTHER


def _is_closed(tags):
    """Everything it was is out of use. A fuel station without a shop (shop=no) and a ruin are still places."""
    if any(tags.get(key) == "yes" for key in OSM_CLOSED_KEYS) and "historic" not in tags:
        return True
    values = [tags[key] for key in OSM_KEYS if key in tags]
    if values:
        return OSM_NOT_IN_USE.issuperset(values)
    return any(prefix + key in tags for prefix in OSM_CLOSED_PREFIXES for key in OSM_KEYS)


def _classify_osm(tags, name):
    found = []
    for key in OSM_KEYS:
        for value in tags.get(key, "").split(";"):
            value = value.strip()
            if not value or value in OSM_NOT_IN_USE or value not in OSM_ONLY_VALUES.get(key, {value}):
                continue
            if value == "place_of_worship":
                found.append(_worship(tags.get("religion"), name))
            else:
                found.append(OSM_CLASSES.get(key, {}).get(value, OTHER))
    return min(found, key=lambda c: c[1], default=None)


def _classify_overture(category, name):
    category = category or ""
    if category in OVERTURE_CLASSES:
        found = OVERTURE_CLASSES[category]
        return REPAIR if found == BIKE and _sells_motorcycles(name) else found
    if category.endswith(WORSHIP_SUFFIX):
        return _worship(category[: -len(WORSHIP_SUFFIX)].strip("_"), name)
    return OTHER


def _sells_motorcycles(name):
    """Overture files many motorcycle and tyre workshops under bike_store. "Sepeda motor" is a motorcycle."""
    if not MOTORCYCLE_NAME.search(name) or BICYCLE_NAME.search(name):
        return False
    return "motor" in name.lower() or "sepeda" not in name.lower()


def _is_named(workshop, name, exceptions=None):
    match = workshop.search(name)
    if not match or (exceptions and exceptions.search(name)):
        return False
    return not NOT_BEFORE_WORKSHOP.search(name[: match.start()])


def _workshop_by_name(name):
    if _is_named(BICYCLE_SHOP_NAME, name, NOT_BICYCLE_SHOP_NAME):
        return BIKE
    if (
        _is_named(MOTORCYCLE_WORKSHOP_NAME, name, NOT_MOTORCYCLE_WORKSHOP_NAME)
        or _is_named(NAMED_MOTOR_WORKSHOP, name, NOT_NAMED_MOTOR_WORKSHOP)
        or _is_named(TYRE_REPAIR_NAME, name)
    ):
        return REPAIR
    return None


def classify(source, tags_or_category, name):
    """(tier, rank, kind), or None when it is not a place. [source] is "osm" (tags) or "overture" (category)."""
    if GATE_NAME.search(name):
        return None
    if source == "osm":
        if tags_or_category.get("barrier") in OSM_GATES or _is_closed(tags_or_category):
            return None
        found = _classify_osm(tags_or_category, name)
    else:
        found = _classify_overture(tags_or_category, name)
    workshop = _workshop_by_name(name)
    if workshop:
        return workshop
    if found == OTHER and MINIMARKET_NAME.search(name):
        return SHOP
    return found


def make_place(source, tags_or_category, name, lon, lat, confidence=None):
    shown = clean_name(name)
    # The whole name: the part that is cut off can say what the place is.
    found = classify(source, tags_or_category, _readable(name)) if shown else None
    if found is None:
        return None
    tier, rank, kind = found
    return Place(shown, kind, tier, rank, lon, lat, confidence)


def distance_m(a, b):
    x = math.radians(b.lon - a.lon) * math.cos(math.radians((a.lat + b.lat) / 2))
    return math.hypot(x, math.radians(b.lat - a.lat)) * EARTH_RADIUS_M


def _numbers(name):
    return set(re.findall(r"\d+", name))


def _similarity(a, b):
    matcher = SequenceMatcher(None, a.replace(" ", ""), b.replace(" ", ""), autojunk=False)
    return matcher.ratio() if matcher.quick_ratio() >= MIN_WORD_SIMILARITY else 0


def _similar(a, b):
    """Nearly the same letters, and no word replaced by another: "SMA PGRI Jayapura" is not "SMA Korpri Jayapura"."""
    if _similarity(a, b) < MIN_SIMILARITY:
        return False
    only_a = " ".join(word for word in a.split() if word not in b.split())
    only_b = " ".join(word for word in b.split() if word not in a.split())
    return not only_a or not only_b or _similarity(only_a, only_b) >= MIN_WORD_SIMILARITY


def _only_type_before(long, short):
    """[long] contains [short], with nothing but words for its type before it."""
    before, _, _ = f" {long} ".partition(f" {short} ")
    return TYPE_WORDS.issuperset(before.split())


def is_same(a, b):
    metres = distance_m(a, b)
    if metres > SAME_NAME_M:
        return False
    name_a, name_b = normalize(a.name), normalize(b.name)
    if a.confidence is None and b.confidence is None:
        return name_a == name_b and metres <= SAME_NAME_OSM_M
    if name_a == name_b:
        return True
    if a.kind != b.kind or metres > SIMILAR_NAME_M:
        return False
    numbers_a, numbers_b = _numbers(name_a), _numbers(name_b)
    if numbers_a and numbers_b and numbers_a != numbers_b:
        return False
    short, long = sorted((name_a, name_b), key=len)
    if " " in short and f" {short} " in f" {long} ":
        return _only_type_before(long, short)
    return _similar(short, long) or (metres <= FIRST_WORD_M and long.split()[0] == short)


def _min_confidence(place):
    return MIN_CONFIDENCE_WORKSHOP if place.kind in WORKSHOP_KINDS else MIN_CONFIDENCE


def merge(osm, overture, on_duplicate=None):
    """All places once, most important first. OpenStreetMap wins from Overture, then the highest confidence.

    [on_duplicate] is called with (kept, dropped) for every duplicate, to check the rules on real data.
    """
    trusted = [place for place in overture if (place.confidence or 0) >= _min_confidence(place)]
    # Name and position make the order, and so the file, the same on every run.
    osm = sorted(osm, key=lambda p: (p.rank, p.name, p.lon, p.lat))
    trusted.sort(key=lambda p: (-p.confidence, p.rank, p.name, p.lon, p.lat))
    grid = defaultdict(list)
    kept = []
    for place in osm + trusted:
        column, row = math.floor(place.lon / CELL_DEGREES), math.floor(place.lat / CELL_DEGREES)
        nearby = (p for c in (-1, 0, 1) for r in (-1, 0, 1) for p in grid.get((column + c, row + r), ()))
        double = next((p for p in nearby if is_same(p, place)), None)
        if double is None:
            grid[column, row].append(place)
            kept.append(place)
        elif on_duplicate:
            on_duplicate(double, place)
    return sorted(kept, key=lambda p: p.rank)


def _tile_position(place):
    """Web Mercator position in tiles at ZOOM."""
    tiles = 2**ZOOM
    x = (place.lon + 180) / 360 * tiles
    y = (1 - math.asinh(math.tan(math.radians(place.lat))) / math.pi) / 2 * tiles
    return x, y


def tile_of(place):
    x, y = _tile_position(place)
    return int(x), int(y)


def _varint(value):
    out = bytearray()
    while value > 127:
        out.append(value & 127 | 128)
        value >>= 7
    out.append(value)
    return bytes(out)


def _number_field(field, value):
    return _varint(field << 3) + _varint(value)


def _bytes_field(field, content):
    return _varint(field << 3 | 2) + _varint(len(content)) + content


def _encode_layer(name, places):
    """One layer of points, per the Mapbox Vector Tile 2.1 specification."""
    keys = ("name", "kind", "rank")
    values = {}
    features = b""
    for place in places:
        tags = b""
        for key, value in enumerate((place.name, place.kind, place.rank)):
            tags += _varint(key) + _varint(values.setdefault(value, len(values)))
        x, y = (int(position % 1 * TILE_EXTENT) for position in _tile_position(place))
        # MoveTo with one point; the coordinates are zigzag encoded and never negative here.
        geometry = _varint(1 << 3 | 1) + _varint(x << 1) + _varint(y << 1)
        features += _bytes_field(2, _bytes_field(2, tags) + _number_field(3, 1) + _bytes_field(4, geometry))
    layer = _bytes_field(1, name.encode()) + features
    for key in keys:
        layer += _bytes_field(3, key.encode())
    for value in values:
        content = _bytes_field(1, value.encode()) if isinstance(value, str) else _number_field(5, value)
        layer += _bytes_field(4, content)
    return _bytes_field(3, layer + _number_field(5, TILE_EXTENT) + _number_field(15, 2))


def encode_tile(places):
    """The vector tile (not compressed) of places that are all in the same tile, most important first.

    One layer, because the map pays for each layer in every frame. Where names of one tile collide the first place wins;
    between tiles the order is up to the map.
    """
    return _encode_layer(LAYER, sorted(places, key=lambda p: p.rank))
