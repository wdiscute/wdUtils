# generates the config screen icons as white pngs, tinted in game
# edit the art below and run: python tools/config_icons.py
import os
import struct
import zlib

ICONS = {
    # traced from the unifont ↺ glyph
    "reset": [
        ".#.###",
        "#..##.",
        "#..#.#",
        "#....#",
        "#....#",
        ".####.",
    ],
    # traced from the unifont ▸ glyph
    "collapsed": [
        "##..",
        "####",
        "####",
        "##..",
    ],
    # traced from the unifont ▾ glyph
    "expanded": [
        "######",
        ".####.",
        "..##..",
    ],
    # traced from the default font ‹ glyph
    "left": [
        "..#",
        ".#.",
        "#..",
        ".#.",
        "..#",
    ],
    # traced from the default font › glyph
    "right": [
        "#..",
        ".#.",
        "..#",
        ".#.",
        "#..",
    ],
}

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "wdutils", "textures", "gui", "config")


def png(rows):
    w = len(rows[0])
    h = len(rows)
    raw = b""
    for row in rows:
        raw += b"\x00" + b"".join(b"\xff\xff\xff\xff" if c == "#" else b"\x00\x00\x00\x00" for c in row)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b""))


os.makedirs(OUT, exist_ok=True)
for name, rows in ICONS.items():
    with open(os.path.join(OUT, name + ".png"), "wb") as f:
        f.write(png(rows))
    print(name, len(rows[0]), "x", len(rows))
