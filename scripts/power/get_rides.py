#!/usr/bin/env python3
"""Rides with a real power meter, to measure POWER EST against (T38.1): python3 scripts/power/get_rides.py <folder>

Source: GoldenCheetah OpenData, https://osf.io/6hfpz/ (CC0 1.0, anonymous, no positions). Picks riders and rides
with a fixed seed, so another run gives the same sample. Writes <folder>/tune (to improve the formula with) and
<folder>/check (other riders, only to test the result). First line of a file: "weight,<kg>". Keep it out of the repo.
"""
import csv
import io
import json
import pathlib
import random
import sys
import tempfile
import urllib.request
import zipfile

FILES = "https://api.osf.io/v2/nodes/6hfpz/files/osfstorage/?page%5Bsize%5D=100&page={}"
SEED = 38
TUNE_RIDERS, CHECK_RIDERS, RIDES_PER_RIDER = 10, 5, 8
MB = 1_000_000
ARCHIVE_BYTES = (4 * MB, 25 * MB)
MAX_MEMBER_BYTES = 60 * MB
# time, distance, power, cadence, altitude and position (= ridden outside) must be recorded
NEEDED = "TDPCAG"
# from 100 km on the distance has too few decimals for a speed per second
KM, MIN_S, WATTS, KG = (20, 100), 3600, (60, 400), (45, 130)
DEFAULT_KG = 75.0  # GoldenCheetah's own default: most likely never filled in
MAX_DROPOUT = 0.05
BIKE_KG, GRAVITY = 9, 9.81
CLIMB_S, CLIMB_GRADE = 120, (0.03, 0.2)


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"}), timeout=120)


def value(metrics, name):
    v = metrics.get(name, 0)
    return float(v[0] if isinstance(v, list) else v)


def is_usable(ride):
    m = ride["METRICS"]
    kg = value(m, "athlete_weight")
    return (ride["sport"] == "Bike" and all(c in ride["data"] for c in NEEDED)
            and KM[0] <= value(m, "total_distance") < KM[1] and value(m, "time_riding") >= MIN_S
            and WATTS[0] <= value(m, "average_power") <= WATTS[1]
            and KG[0] <= kg <= KG[1] and kg != DEFAULT_KG and value(m, "elevation_gain") > 0)


def has_steady_power(text):
    """Pedalling without watts is a dropout; the average of such a ride is not the truth."""
    rows = [(float(r["power"]), float(r["cad"])) for r in csv.DictReader(io.StringIO(text))]
    pedalling = [w for w, cadence in rows if cadence > 0]
    return bool(pedalling) and sum(w == 0 for w in pedalling) <= MAX_DROPOUT * len(pedalling)


def has_possible_power(rides):
    """On climbs the measured energy must be at least what lifts rider and bike, else the watts or the weight are wrong."""
    measured = needed = 0.0
    for kg, text in rides:
        rows = [(float(r["secs"]), float(r["km"]) * 1000, float(r["power"]), float(r["alt"]))
                for r in csv.DictReader(io.StringIO(text))]
        for start in range(0, len(rows) - CLIMB_S, CLIMB_S):
            part = rows[start:start + CLIMB_S + 1]
            distance, height = part[-1][1] - part[0][1], part[-1][3] - part[0][3]
            if (part[-1][0] - part[0][0] == CLIMB_S and distance > 0
                    and CLIMB_GRADE[0] <= height / distance <= CLIMB_GRADE[1]):
                measured += sum(r[2] for r in part[1:])
                needed += (kg + BIKE_KG) * GRAVITY * height
    return measured > needed > 0


def read(archive, name):
    if archive.getinfo(name).file_size > MAX_MEMBER_BYTES:
        raise ValueError(f"{name} is too large")
    return archive.read(name).decode()


def rides_of(path, rng):
    """(weight, csv text) of a rider's usable rides, or None when there are too few"""
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        rides = json.loads(read(archive, next(n for n in names if n.endswith(".json"))))["RIDES"]
        # The csv is named after the local start time, the json has UTC: match on order when both are complete.
        files = sorted(n for n in names if n.endswith(".csv"))
        with_data = sorted((r for r in rides if r["data"].strip("-")), key=lambda r: r["date"])
        if len(files) != len(with_data):
            return None
        pairs = [(value(r["METRICS"], "athlete_weight"), f) for r, f in zip(with_data, files) if is_usable(r)]
        rng.shuffle(pairs)
        found = []
        for kg, name in pairs:
            text = read(archive, name)
            if has_steady_power(text):
                found.append((kg, text))
            if len(found) == RIDES_PER_RIDER:
                return found if has_possible_power(found) else None
    return None


def main(folder):
    rng = random.Random(SEED)
    first = json.load(get(FILES.format(1)))
    pages = list(range(1, -(-first["links"]["meta"]["total"] // 100) + 1))
    rng.shuffle(pages)
    riders = 0
    for page in pages:
        files = [f for f in json.load(get(FILES.format(page)))["data"]
                 if ARCHIVE_BYTES[0] <= (f["attributes"]["size"] or 0) <= ARCHIVE_BYTES[1]]
        if not files:
            continue
        file = rng.choice(sorted(files, key=lambda f: f["attributes"]["name"]))
        name = file["attributes"]["name"][:8]
        with tempfile.NamedTemporaryFile(suffix=".zip") as tmp:
            tmp.write(get(file["links"]["download"]).read(ARCHIVE_BYTES[1] + MB))
            tmp.flush()
            try:
                found = rides_of(tmp.name, rng)
            except (ValueError, KeyError, StopIteration, zipfile.BadZipFile) as error:
                print(name, "skipped:", error, flush=True)
                continue
        if not found:
            print(name, "skipped: too few usable rides or impossible watts", flush=True)
            continue
        target = folder / ("tune" if riders < TUNE_RIDERS else "check")
        target.mkdir(parents=True, exist_ok=True)
        for i, (kg, text) in enumerate(found, 1):
            (target / f"{name}-{i}.csv").write_text(f"weight,{kg:g}\n{text}")
        riders += 1
        print(name, "->", target.name, f"{found[0][0]:g} kg", flush=True)
        if riders == TUNE_RIDERS + CHECK_RIDERS:
            return


if __name__ == "__main__":
    main(pathlib.Path(sys.argv[1]))
