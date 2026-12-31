#!/usr/bin/env python3
"""Makes app/src/main/assets/elevation/geoid.bin: the sea level against the GPS ellipsoid, every half degree (T38.3c).

Source: EGM96 (NIMA/NGA and NASA, public domain) as a 15 minute grid, packed by GeographicLib (MIT):
https://downloads.sourceforge.net/project/geographiclib/geoids-distrib/egm96-15.tar.bz2

    python3 -I scripts/geoid/make_geoid.py egm96-15.pgm app/src/main/assets/elevation/geoid.bin

Output: signed bytes in meters, 361 rows from 90° N to 90° S with 720 columns from 0° E.
"""
import struct
import sys

STEP = 2  # of the 15 minute grid


def read_pgm(data):
    """Width, height and the heights in meters of a GeographicLib grid."""
    offset = scale = None
    start, header = 0, []
    while len(header) < 3:
        end = data.index(b"\n", start)
        line, start = data[start:end], end + 1
        if line.startswith(b"# Offset"):
            offset = float(line.split()[2])
        elif line.startswith(b"# Scale"):
            scale = float(line.split()[2])
        elif not line.startswith(b"#"):
            header.append(line)
    width, height = map(int, header[1].split())
    values = struct.unpack_from(f">{width * height}H", data, start)
    return width, height, [offset + scale * value for value in values]


def main(source, target):
    with open(source, "rb") as file:
        width, height, meters = read_pgm(file.read())
    grid = [round(meters[row * width + column]) for row in range(0, height, STEP) for column in range(0, width, STEP)]
    with open(target, "wb") as file:
        file.write(struct.pack(f"{len(grid)}b", *grid))
    print(f"{len(grid)} values, {min(grid)} to {max(grid)} m")


if __name__ == "__main__":
    main(*sys.argv[1:])
