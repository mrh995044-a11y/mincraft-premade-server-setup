"""
Procedural 32x32 Studio Pixel-Art & Animated Sprite-Sheet Renderer
for the CyberCraft Server Resource Pack (Purpur 1.21.11).

Pure Python stdlib (no Pillow/NumPy required).
"""

from __future__ import annotations

import math
import struct
import zlib
from typing import Callable

RGBA = tuple[int, int, int, int]
T: RGBA = (0, 0, 0, 0)


def hex_rgba(h: str, a: int = 255) -> RGBA:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def lerp_rgba(c1: RGBA, c2: RGBA, t: float) -> RGBA:
    t = max(0.0, min(1.0, t))
    return (
        int(round(c1[0] + (c2[0] - c1[0]) * t)),
        int(round(c1[1] + (c2[1] - c1[1]) * t)),
        int(round(c1[2] + (c2[2] - c1[2]) * t)),
        int(round(c1[3] + (c2[3] - c1[3]) * t)),
    )


def darken(c: RGBA, factor: float = 0.35) -> RGBA:
    # Hue-preserving deep shadow for crisp outlines
    return (
        max(6, int(c[0] * factor)),
        max(6, int(c[1] * factor)),
        max(12, int(min(255, c[2] * (factor + 0.08)))),
        c[3],
    )


def brighten(c: RGBA, amt: float = 0.45) -> RGBA:
    return lerp_rgba(c, (255, 255, 255, c[3]), amt)


def encode_png(width: int, height: int, rows: list[list[RGBA]]) -> bytes:
    raw = bytearray()
    for row in rows:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 9)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


class Canvas:
    def __init__(self, w: int = 32, h: int = 32) -> None:
        self.w = w
        self.h = h
        self.px: list[list[RGBA]] = [[T for _ in range(w)] for _ in range(h)]

    def put(self, x: int, y: int, c: RGBA) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            if c[3] == 0:
                return
            if c[3] == 255 or self.px[y][x][3] == 0:
                self.px[y][x] = c
            else:
                a = c[3] / 255.0
                b = self.px[y][x]
                self.px[y][x] = (
                    int(c[0] * a + b[0] * (1.0 - a)),
                    int(c[1] * a + b[1] * (1.0 - a)),
                    int(c[2] * a + b[2] * (1.0 - a)),
                    min(255, max(b[3], c[3])),
                )

    def get(self, x: int, y: int) -> RGBA:
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y][x]
        return T

    def rect(self, x0: int, y0: int, x1: int, y1: int, c: RGBA) -> None:
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for x in range(min(x0, x1), max(x0, x1) + 1):
                self.put(x, y, c)

    def disc(self, cx: float, cy: float, r: float, c_inner: RGBA, c_outer: RGBA | None = None) -> None:
        c_outer = c_outer or c_inner
        r2 = r * r
        for y in range(self.h):
            for x in range(self.w):
                d2 = (x - cx) ** 2 + (y - cy) ** 2
                if d2 <= r2:
                    t = math.sqrt(d2) / max(0.001, r)
                    self.put(x, y, lerp_rgba(c_inner, c_outer, t))

    def ring(self, cx: float, cy: float, r_in: float, r_out: float, c: RGBA, tilt: float = 1.0, rot: float = 0.0) -> None:
        cr, sr = math.cos(rot), math.sin(rot)
        for y in range(self.h):
            for x in range(self.w):
                dx, dy = x - cx, y - cy
                rx = dx * cr - dy * sr
                ry = (dx * sr + dy * cr) / max(0.15, tilt)
                d = math.hypot(rx, ry)
                if r_in <= d <= r_out:
                    self.put(x, y, c)

    def line(self, x0: float, y0: float, x1: float, y1: float, c: RGBA, radius: float = 0.6) -> None:
        steps = max(2, int(math.hypot(x1 - x0, y1 - y0) * 3))
        for i in range(steps + 1):
            t = i / steps
            px = x0 + (x1 - x0) * t
            py = y0 + (y1 - y0) * t
            if radius <= 0.65:
                self.put(int(round(px)), int(round(py)), c)
            else:
                self.disc(px, py, radius, c, c)

    def bezier(self, p0: tuple[float, float], p1: tuple[float, float], p2: tuple[float, float],
               c_start: RGBA, c_end: RGBA, r_start: float, r_end: float) -> None:
        steps = 48
        for i in range(steps + 1):
            t = i / steps
            mt = 1.0 - t
            x = mt * mt * p0[0] + 2 * mt * t * p1[0] + t * t * p2[0]
            y = mt * mt * p0[1] + 2 * mt * t * p1[1] + t * t * p2[1]
            c = lerp_rgba(c_start, c_end, t)
            r = r_start + (r_end - r_start) * t
            self.disc(x, y, r, c, c)

    def diamond(self, cx: float, cy: float, rx: float, ry: float, c_center: RGBA, c_edge: RGBA) -> None:
        for y in range(self.h):
            for x in range(self.w):
                v = abs(x - cx) / max(0.1, rx) + abs(y - cy) / max(0.1, ry)
                if v <= 1.0:
                    self.put(x, y, lerp_rgba(c_center, c_edge, v))

    def star(self, cx: float, cy: float, r_long: float, r_short: float, c_core: RGBA, c_arm: RGBA) -> None:
        self.line(cx - r_long, cy, cx + r_long, cy, c_arm, 0.55)
        self.line(cx, cy - r_long, cx, cy + r_long, c_arm, 0.55)
        self.line(cx - r_short, cy - r_short, cx + r_short, cy + r_short, c_arm, 0.45)
        self.line(cx - r_short, cy + r_short, cx + r_short, cy - r_short, c_arm, 0.45)
        self.disc(cx, cy, max(1.1, r_long * 0.35), c_core, c_arm)

    def lightning(self, pts: list[tuple[float, float]], c_core: RGBA, c_glow: RGBA, r: float = 0.85) -> None:
        for i in range(len(pts) - 1):
            self.line(pts[i][0], pts[i][1], pts[i + 1][0], pts[i + 1][1], c_glow, r + 0.55)
        for i in range(len(pts) - 1):
            self.line(pts[i][0], pts[i][1], pts[i + 1][0], pts[i + 1][1], c_core, max(0.45, r - 0.3))

    def shade_bevel(self) -> None:
        # Subtle NW-highlight / SE-shadow shading across opaque pixels
        out = [row[:] for row in self.px]
        for y in range(self.h):
            for x in range(self.w):
                c = self.px[y][x]
                if c[3] < 200:
                    continue
                nw_empty = self.get(x - 1, y - 1)[3] < 80
                se_empty = self.get(x + 1, y + 1)[3] < 80
                if nw_empty and not se_empty:
                    out[y][x] = brighten(c, 0.25)
                elif se_empty and not nw_empty:
                    out[y][x] = lerp_rgba(c, darken(c, 0.55), 0.5)
        self.px = out

    def outline(self, border_color: RGBA | None = None) -> None:
        out = [row[:] for row in self.px]
        for y in range(self.h):
            for x in range(self.w):
                if self.px[y][x][3] >= 100:
                    continue
                neighbors = [self.get(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
                opaque = [n for n in neighbors if n[3] >= 180]
                if opaque:
                    if border_color is not None:
                        out[y][x] = border_color
                    else:
                        avg = (
                            sum(n[0] for n in opaque) // len(opaque),
                            sum(n[1] for n in opaque) // len(opaque),
                            sum(n[2] for n in opaque) // len(opaque),
                            255,
                        )
                        out[y][x] = darken(avg, 0.28)
        self.px = out


def render_animated(draw_fn: Callable[[Canvas, int], None], frames: int = 4) -> bytes:
    all_rows: list[list[RGBA]] = []
    for f in range(frames):
        c = Canvas(32, 32)
        draw_fn(c, f)
        all_rows.extend(c.px)
    return encode_png(32, 32 * frames, all_rows)


def render_static(draw_fn: Callable[[Canvas], None]) -> bytes:
    c = Canvas(32, 32)
    draw_fn(c)
    return encode_png(32, 32, c.px)


# ===========================================================================
# 1. HAND OF GOD — 9 Armored Cosmic Infinity Gauntlet Variants (32x32 Animated)
# ===========================================================================
def _draw_gauntlet_base(c: Canvas, gold_hi: RGBA, gold_mid: RGBA, gold_sh: RGBA, cuff_accent: RGBA,
                        gem_colors: list[RGBA], center_glow: RGBA) -> None:
    # Armored wrist cuff (bottom, flared)
    for y in range(21, 29):
        t = (y - 21) / 8.0
        half = int(4 + t * 1.5)
        for x in range(15 - half, 17 + half):
            edge = abs(x - 15.5) >= half - 0.5
            if edge:
                c.put(x, y, gold_sh)
            elif x in (14, 15, 16):
                c.put(x, y, cuff_accent if (y % 2 == 0) else gold_hi)
            else:
                c.put(x, y, lerp_rgba(gold_hi, gold_mid, (x - (15 - half)) / max(1, half * 2)))
    # Gold collar ring
    c.rect(10, 19, 21, 20, gold_hi)
    c.rect(11, 20, 20, 20, gold_mid)

    # Armored palm / backhand plate
    for y in range(10, 20):
        for x in range(9, 22):
            if (x == 9 or x == 21) and y in (10, 19):
                continue
            tone = lerp_rgba(gold_hi, gold_sh, ((x - 9) * 0.45 + (y - 10) * 0.55) / 11.0)
            c.put(x, y, tone)

    # 4 armored finger knuckles + raised gauntlet fingers (rows 4..10)
    finger_xs = [(9, 11), (12, 14), (15, 17), (18, 20)]
    heights = [6, 4, 5, 7]
    for idx, ((x0, x1), top_y) in enumerate(zip(finger_xs, heights)):
        for y in range(top_y, 11):
            for x in range(x0, x1 + 1):
                c.put(x, y, gold_hi if x == x0 and y < 9 else gold_mid if y % 2 == 0 else gold_sh)
        # Knuckle gem socket
        c.put((x0 + x1) // 2, 10, gem_colors[idx % len(gem_colors)])
        c.put((x0 + x1) // 2, 9, brighten(gem_colors[idx % len(gem_colors)], 0.5))

    # Armored articulated thumb on right side
    for y in range(11, 17):
        for x in range(21, 25):
            if y == 11 and x >= 23:
                continue
            if y == 16 and x >= 24:
                continue
            c.put(x, y, gold_hi if y < 13 else gold_mid)
    c.put(22, 13, gem_colors[-1])

    # Central backhand energy socket
    c.disc(15.0, 14.5, 3.2, gold_sh, gold_sh)
    c.disc(15.0, 14.5, 2.5, brighten(center_glow, 0.55), center_glow)
    c.put(14, 13, hex_rgba("#ffffff"))
    c.shade_bevel()
    c.outline(darken(gold_sh, 0.25))


def draw_hog_celestial(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#ffe76b"), hex_rgba("#7df3ff"), hex_rgba("#ffdf59"), hex_rgba("#ffffff"), hex_rgba("#ffb833")]
    _draw_gauntlet_base(c, hex_rgba("#fff099"), hex_rgba("#e5a935"), hex_rgba("#7a4a12"),
                        hex_rgba("#52d1ff"), gems, hex_rgba("#fff587"))
    # Orbiting miniature Sun & Silver Crescent Moon above knuckles
    ang = f * (math.pi / 2.0)
    sx, sy = 7.5 + math.cos(ang) * 1.5, 6.5 + math.sin(ang) * 1.2
    c.disc(sx, sy, 4.2, hex_rgba("#ffffff"), hex_rgba("#ff8c1a"))
    c.star(sx, sy, 5.2, 2.5, hex_rgba("#ffffff"), hex_rgba("#ffe46b"))
    mx, my = 24.5 - math.cos(ang) * 1.0, 6.5 - math.sin(ang) * 1.0
    c.disc(mx, my, 3.3, hex_rgba("#e6f7ff"), hex_rgba("#6bbcff"))
    c.disc(mx + 1.4, my - 0.8, 2.4, T, T)  # hollow crescent cutout look
    for y in range(int(my - 3), int(my + 4)):
        for x in range(int(mx - 3), int(mx + 4)):
            if (x - (mx + 1.5)) ** 2 + (y - (my - 0.8)) ** 2 < 5.2 and math.hypot(x - mx, y - my) < 3.4:
                c.px[y][x] = hex_rgba("#121a38", 0)
    c.outline(hex_rgba("#1c1108"))


def draw_hog_time(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#42ffd9"), hex_rgba("#ffe14d"), hex_rgba("#19c49e"), hex_rgba("#8affef")]
    _draw_gauntlet_base(c, hex_rgba("#f5d167"), hex_rgba("#c78e28"), hex_rgba("#5e3e0c"),
                        hex_rgba("#38ffd3"), gems, hex_rgba("#38ffd3"))
    # Spinning glowing temporal clockwork halo
    c.ring(15.5, 13.5, 9.2, 10.6, hex_rgba("#4fffe0"), tilt=0.55, rot=-0.35)
    c.ring(15.5, 13.5, 8.2, 9.0, hex_rgba("#ffe261"), tilt=0.55, rot=-0.35)
    # Rotating clock hand & ticks on backhand gem
    ang = f * (math.pi / 2.0)
    c.line(15, 14, 15 + math.cos(ang) * 3.5, 14 + math.sin(ang) * 3.5, hex_rgba("#ffffff"), 0.5)
    c.star(25, 7 + (f % 2), 3.0, 1.5, hex_rgba("#ffffff"), hex_rgba("#52ffdf"))
    c.outline(hex_rgba("#161108"))


def draw_hog_reality(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#ff2e7a"), hex_rgba("#d914ff"), hex_rgba("#ff7ac6"), hex_rgba("#ff3d4d")]
    _draw_gauntlet_base(c, hex_rgba("#ff7aa8"), hex_rgba("#9c1d4c"), hex_rgba("#400b24"),
                        hex_rgba("#e836ff"), gems, hex_rgba("#ff2674"))
    # Floating hexagonal reality fracture shards
    offsets = [(5, 7 + (f % 2)), (25, 6 - (f % 2)), (6, 22 - (f % 2)), (25, 21 + (f % 2))]
    for idx, (ox, oy) in enumerate(offsets):
        col = hex_rgba("#ff3b8e") if idx % 2 == 0 else hex_rgba("#cf4fff")
        c.diamond(ox, oy, 2.8, 3.6, hex_rgba("#ffffff"), col)
    c.outline(hex_rgba("#1f0614"))


def draw_hog_matter(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#ff3b3b"), hex_rgba("#ff9f2e"), hex_rgba("#3be8ff"),
            hex_rgba("#3bff6e"), hex_rgba("#c842ff"), hex_rgba("#ffe742")]
    _draw_gauntlet_base(c, hex_rgba("#ffe38a"), hex_rgba("#d1952c"), hex_rgba("#613d0f"),
                        hex_rgba("#a83eff"), gems, hex_rgba("#c842ff"))
    # Disintegration ember ash motes rising on the right
    for i in range(6):
        ax = 23 + ((i * 3 + f) % 7)
        ay = 4 + ((i * 5 - f * 2) % 14)
        c.put(ax, ay, hex_rgba("#ffaa42") if (i + f) % 2 == 0 else hex_rgba("#b0b8c9"))
        c.put(ax - 1, ay + 1, hex_rgba("#6e7285"))
    c.outline(hex_rgba("#18100a"))


def draw_hog_telekinesis(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#ff3859"), hex_rgba("#ff8297"), hex_rgba("#ff1f44"), hex_rgba("#ffffff")]
    _draw_gauntlet_base(c, hex_rgba("#ff7a8a"), hex_rgba("#c92442"), hex_rgba("#590b1d"),
                        hex_rgba("#ff4d6d"), gems, hex_rgba("#ff1f44"))
    # Twin intersecting psychic crimson force rings
    c.ring(15.5, 13.0, 9.5, 10.9, hex_rgba("#ff4d6d"), tilt=0.45, rot=0.55 + f * 0.25)
    c.ring(15.5, 13.0, 9.5, 10.9, hex_rgba("#ffb3c1"), tilt=0.45, rot=-0.55 - f * 0.25)
    c.outline(hex_rgba("#24060e"))


def draw_hog_speed(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#38e8ff"), hex_rgba("#ffe247"), hex_rgba("#ffffff"), hex_rgba("#14aaff")]
    _draw_gauntlet_base(c, hex_rgba("#99e9ff"), hex_rgba("#248cd6"), hex_rgba("#0d3669"),
                        hex_rgba("#ffe74d"), gems, hex_rgba("#42f5ff"))
    # Swept aerodynamic golden wings on left & speed streaks
    c.bezier((10, 16), (4, 11), (3, 4), hex_rgba("#ffe247"), hex_rgba("#42f5ff"), 1.6, 0.7)
    c.bezier((10, 18), (5, 15), (4, 9), hex_rgba("#ffb81f"), hex_rgba("#ffffff"), 1.3, 0.6)
    for sy in (8, 12, 17, 22):
        sx = 23 + ((sy + f * 2) % 4)
        c.line(sx, sy, min(30, sx + 5), sy - 2, hex_rgba("#5ef2ff"), 0.55)
    c.outline(hex_rgba("#081933"))


def draw_hog_heat_vision(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#ff3300"), hex_rgba("#ff9900"), hex_rgba("#fff275"), hex_rgba("#ff1900")]
    _draw_gauntlet_base(c, hex_rgba("#ff9e5e"), hex_rgba("#b82914"), hex_rgba("#4d0d08"),
                        hex_rgba("#ffbb29"), gems, hex_rgba("#fff066"))
    # Twin diagonal white-hot laser beams blasting from palm core
    pulse = 0.7 if f % 2 == 0 else 1.1
    c.line(15, 14, 30, 3, hex_rgba("#ff2600"), 1.5 + pulse * 0.4)
    c.line(15, 14, 30, 3, hex_rgba("#fff7a8"), 0.7)
    c.line(15, 14, 3, 4, hex_rgba("#ff2600"), 1.3 + pulse * 0.3)
    c.line(15, 14, 3, 4, hex_rgba("#fff7a8"), 0.6)
    c.outline(hex_rgba("#240502"))


def draw_hog_void(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#b64dff"), hex_rgba("#00f0ff"), hex_rgba("#7214cc"), hex_rgba("#f0b5ff")]
    _draw_gauntlet_base(c, hex_rgba("#9c78cc"), hex_rgba("#4a267a"), hex_rgba("#1b0c33"),
                        hex_rgba("#00f0ff"), gems, hex_rgba("#9929ff"))
    # Pitch-black Black Hole sphere with swirling neon accretion halo above gauntlet
    c.ring(15.5, 13.5, 7.2, 9.8, hex_rgba("#c366ff"), tilt=0.45, rot=-0.45 + f * 0.2)
    c.ring(15.5, 13.5, 5.8, 7.2, hex_rgba("#00f0ff"), tilt=0.45, rot=-0.45 + f * 0.2)
    c.disc(15.5, 13.5, 4.0, hex_rgba("#070210"), hex_rgba("#180633"))
    c.ring(15.5, 13.5, 3.6, 4.4, hex_rgba("#e4b3ff"), tilt=1.0, rot=0.0)
    c.outline(hex_rgba("#0b031a"))


def draw_hog_electro(c: Canvas, f: int) -> None:
    gems = [hex_rgba("#47f0ff"), hex_rgba("#ffe847"), hex_rgba("#ffffff"), hex_rgba("#1ca3ff")]
    _draw_gauntlet_base(c, hex_rgba("#a8d6ff"), hex_rgba("#3872b8"), hex_rgba("#162c54"),
                        hex_rgba("#4ff5ff"), gems, hex_rgba("#7afaff"))
    # Jagged animated Tesla lightning arcs crackling around knuckles
    shift = 1.5 if f % 2 == 0 else -1.0
    c.lightning([(9, 10), (5, 7 + shift), (7, 4), (3, 2)], hex_rgba("#ffffff"), hex_rgba("#29e6ff"), 0.75)
    c.lightning([(21, 10), (26, 7 - shift), (24, 4), (29, 2)], hex_rgba("#ffffff"), hex_rgba("#ffe44d"), 0.75)
    c.lightning([(15, 6), (17 + shift, 3), (14, 1)], hex_rgba("#ffffff"), hex_rgba("#29e6ff"), 0.65)
    c.outline(hex_rgba("#091630"))


# ===========================================================================
# 2. ELEMENTAL SMP — 5 Mythic Weapons (32x32 Animated Oversized RPG Gear)
# ===========================================================================
def draw_inferno_edge(c: Canvas, f: int) -> None:
    # Dragonbone Magma Greatsword (bottom-left hilt -> top-right sweeping flame blade)
    # Pommel & Handle
    c.disc(5, 26, 2.2, hex_rgba("#ffe45c"), hex_rgba("#b85814"))
    c.line(5, 26, 11, 20, hex_rgba("#3d1c12"), 1.6)
    c.line(6, 25, 10, 21, hex_rgba("#8a3918"), 0.9)
    # Horned Golden Dragon-Wing Crossguard
    c.bezier((6, 15), (10, 19), (12, 20), hex_rgba("#ffb829"), hex_rgba("#ff5e14"), 1.6, 1.1)
    c.bezier((17, 26), (13, 22), (12, 20), hex_rgba("#ffb829"), hex_rgba("#ff5e14"), 1.6, 1.1)
    c.disc(11.5, 20.0, 2.1, hex_rgba("#fff085"), hex_rgba("#ff4800"))
    # Broad Obsidian-Edge Blade + Molten Lava Core Vein
    c.line(12, 19, 28, 3, hex_rgba("#381512"), 3.1)
    c.line(12, 19, 28, 3, hex_rgba("#b32c0d"), 2.2)
    c.line(13, 18, 27, 4, hex_rgba("#ff7e1c"), 1.35)
    # Animated pulsing magma heart vein + floating sparks
    c.line(14, 17, 26, 5, hex_rgba("#fff7a3") if f % 2 == 0 else hex_rgba("#ffd23b"), 0.7)
    c.put(29, 2, hex_rgba("#ffffff"))
    # Flame embers rising off blade
    for i in range(4):
        ex = 16 + i * 3 + ((f + i) % 2)
        ey = 12 - i * 3 - (f % 3)
        c.put(ex, ey, hex_rgba("#ff9d29"))
        c.put(ex - 2, ey + 5, hex_rgba("#ff4b14"))
    c.shade_bevel()
    c.outline(hex_rgba("#240602"))


def draw_tidal_trident(c: Canvas, f: int) -> None:
    # Ornate Atlantean Sea-King Trident
    # Gold & Prismarine Shaft
    c.disc(4.5, 27.0, 1.9, hex_rgba("#61f2ff"), hex_rgba("#0d5c80"))
    c.line(5, 27, 20, 12, hex_rgba("#0a4a6e"), 1.45)
    c.line(5, 27, 20, 12, hex_rgba("#2bc7db"), 0.85)
    # Sculpted Golden Crown Collar + Heart-of-Sea Gem
    c.bezier((14, 9), (18, 13), (22, 17), hex_rgba("#ffe46b"), hex_rgba("#c98a1c"), 1.5, 1.5)
    c.disc(19.5, 12.5, 2.2, hex_rgba("#ffffff"), hex_rgba("#12b8ff"))
    # Center glowing crystal spearhead
    c.line(20, 12, 29, 3, hex_rgba("#00b8ff"), 1.7)
    c.line(20, 12, 29, 3, hex_rgba("#d9fcff"), 0.75)
    # Curved razor outer barbs
    c.bezier((15, 10), (17, 4), (24, 2), hex_rgba("#ffe261"), hex_rgba("#52f2ff"), 1.1, 0.7)
    c.bezier((21, 16), (27, 14), (29, 7), hex_rgba("#ffe261"), hex_rgba("#52f2ff"), 1.1, 0.7)
    # Animated water vortex droplet
    c.put(13 + f, 5, hex_rgba("#8cf7ff"))
    c.put(26, 17 - f, hex_rgba("#8cf7ff"))
    c.shade_bevel()
    c.outline(hex_rgba("#041b2e"))


def draw_tectonic_hammer(c: Canvas, f: int) -> None:
    # Runic Emerald-Basalt Greatmace
    c.disc(5, 27, 2.1, hex_rgba("#8cff5c"), hex_rgba("#385426"))
    c.line(5, 27, 18, 14, hex_rgba("#4a2d15"), 1.65)
    c.line(5, 27, 18, 14, hex_rgba("#c48f3d"), 0.8)
    # Massive Twin-Faced Hammerhead (top-right diagonal block)
    for dy in range(-5, 6):
        for dx in range(-6, 7):
            # rotated 45 deg box around (20, 11)
            px = 20 + int(round((dx - dy) * 0.7))
            py = 11 + int(round((dx + dy) * 0.7))
            is_edge = abs(dx) >= 5 or abs(dy) >= 4
            if is_edge:
                c.put(px, py, hex_rgba("#e8ba46"))
            else:
                # Basalt body with animated emerald tectonic fissure
                is_vein = (abs(dx + dy * 2) <= 1) or (abs(dx - dy) == 3)
                if is_vein:
                    c.put(px, py, hex_rgba("#a3ff6e") if f % 2 == 0 else hex_rgba("#4be358"))
                else:
                    c.put(px, py, hex_rgba("#2d3d2f") if dx < 0 else hex_rgba("#1e2920"))
    # Top emerald crest spire
    c.diamond(24.5, 6.5, 2.5, 2.5, hex_rgba("#d8ffb5"), hex_rgba("#39cc4b"))
    c.shade_bevel()
    c.outline(hex_rgba("#0d170d"))


def draw_stormcaller_bow(c: Canvas, f: int) -> None:
    # Valkyrie Lightning Greatbow with charged thunder arrow
    # Curved recurve storm limbs (left arc)
    c.bezier((21, 3), (6, 8), (6, 16), hex_rgba("#ffdf47"), hex_rgba("#2a75d6"), 1.7, 1.5)
    c.bezier((6, 16), (6, 24), (21, 29), hex_rgba("#2a75d6"), hex_rgba("#ffdf47"), 1.5, 1.7)
    # Glowing crystal bow grip
    c.disc(7.5, 16.0, 2.5, hex_rgba("#ffffff"), hex_rgba("#38e3ff"))
    # Electric plasma bowstring
    c.line(21, 4, 15, 16, hex_rgba("#8cf8ff"), 0.55)
    c.line(15, 16, 21, 28, hex_rgba("#8cf8ff"), 0.55)
    # Charged thunder arrow nocked
    c.line(14, 16, 28, 16, hex_rgba("#ffe45c"), 0.9)
    c.diamond(28, 16, 2.8, 2.0, hex_rgba("#ffffff"), hex_rgba("#38e3ff"))
    # Live electric spark around arrow
    if f % 2 == 0:
        c.lightning([(24, 11), (26, 14), (29, 13)], hex_rgba("#ffffff"), hex_rgba("#42e9ff"), 0.6)
    else:
        c.lightning([(24, 21), (27, 18), (29, 19)], hex_rgba("#ffffff"), hex_rgba("#ffe45c"), 0.6)
    c.shade_bevel()
    c.outline(hex_rgba("#0b1838"))


def draw_abyssal_scythe(c: Canvas, f: int) -> None:
    # Grim-Reaper Crescent Void Scythe
    c.disc(4.5, 27.5, 2.0, hex_rgba("#00f0ff"), hex_rgba("#4e1094"))
    c.line(5, 27, 23, 9, hex_rgba("#1f0c36"), 1.55)
    c.line(5, 27, 23, 9, hex_rgba("#a865ff"), 0.7)
    # Sweeping Double-Tone Void Plasma Crescent Blade
    c.bezier((24, 9), (16, 2), (4, 5), hex_rgba("#7a1ad9"), hex_rgba("#00f0ff"), 3.0, 1.0)
    c.bezier((23, 8), (15, 3), (5, 5), hex_rgba("#d980ff"), hex_rgba("#b8faff"), 1.6, 0.55)
    # Glowing Abyssal Eye embedded in scythe collar
    c.disc(22.0, 9.5, 2.7, hex_rgba("#ffffff"), hex_rgba("#aa2bff"))
    c.put(22, 9, hex_rgba("#0a0214"))
    # Animated drifting void wisps
    c.put(9 + (f % 3), 9 + (f % 2), hex_rgba("#00f0ff"))
    c.put(14 - (f % 2), 11, hex_rgba("#e099ff"))
    c.shade_bevel()
    c.outline(hex_rgba("#100321"))


# ===========================================================================
# 3. ELEMENTAL SMP — 8 Unique Relics & 8 Cores/Tools (32x32)
# ===========================================================================
def draw_fire_relic(c: Canvas, f: int) -> None:
    # Blazing Triple-Tongue Phoenix Ember Relic
    sway = 1.1 if f % 2 == 0 else -1.1
    # Outer dark ruby/crimson flame silhouette
    c.bezier((16, 27), (5, 19), (7 + sway, 6), hex_rgba("#6e0b00"), hex_rgba("#d92b00"), 3.0, 0.9)
    c.bezier((16, 27), (27, 19), (25 - sway, 6), hex_rgba("#6e0b00"), hex_rgba("#d92b00"), 3.0, 0.9)
    c.bezier((16, 27), (15 + sway, 15), (16 - sway, 3), hex_rgba("#ff3d00"), hex_rgba("#ffb319"), 3.6, 1.0)
    # Inner bright blazing solar core + golden ember sparks
    c.bezier((16, 24), (11, 18), (11 + sway * 0.5, 11), hex_rgba("#ff6a00"), hex_rgba("#ffe45c"), 1.8, 0.6)
    c.bezier((16, 24), (21, 18), (21 - sway * 0.5, 11), hex_rgba("#ff6a00"), hex_rgba("#ffe45c"), 1.8, 0.6)
    c.disc(16, 20.5, 4.3, hex_rgba("#ffffff"), hex_rgba("#ffe14d"))
    c.put(9, 4 + (f % 2), hex_rgba("#fff078"))
    c.put(23, 5 + ((f + 1) % 2), hex_rgba("#ff9124"))
    c.shade_bevel()
    c.outline(hex_rgba("#240400"))


def draw_water_relic(c: Canvas, f: int) -> None:
    # Swirling Tidal Triskelion Wave Medallion
    c.ring(16, 16, 8.5, 11.2, hex_rgba("#1066ba"), tilt=1.0, rot=0.0)
    for k in range(3):
        a = k * (2 * math.pi / 3) + f * 0.45
        p0 = (16 + math.cos(a) * 3, 16 + math.sin(a) * 3)
        p1 = (16 + math.cos(a + 0.9) * 10, 16 + math.sin(a + 0.9) * 10)
        p2 = (16 + math.cos(a + 1.8) * 9, 16 + math.sin(a + 1.8) * 9)
        c.bezier(p0, p1, p2, hex_rgba("#9cf9ff"), hex_rgba("#1291e6"), 1.8, 0.8)
    c.disc(16, 16, 3.8, hex_rgba("#ffffff"), hex_rgba("#38dcff"))
    c.outline(hex_rgba("#041d38"))


def draw_earth_relic(c: Canvas, f: int) -> None:
    # Crystal Emerald Geode Cluster
    c.disc(16, 20, 8.5, hex_rgba("#403a34"), hex_rgba("#24201c"))
    crystals = [(11, 14, 3.2, 6.5), (16, 11, 3.8, 8.2), (21, 15, 3.0, 6.0)]
    for cx, cy, rx, ry in crystals:
        col = hex_rgba("#9cff78") if f % 2 == 0 else hex_rgba("#5ee85e")
        c.diamond(cx, cy, rx, ry, hex_rgba("#ffffff"), col)
    c.diamond(16, 18, 4.2, 4.2, hex_rgba("#e8ffcf"), hex_rgba("#20b83a"))
    c.outline(hex_rgba("#101f12"))


def draw_air_relic(c: Canvas, f: int) -> None:
    # Winged Sky Cyclone Crest
    c.bezier((14, 17), (5, 13), (3, 5), hex_rgba("#90d4f7"), hex_rgba("#ffffff"), 2.2, 1.0)
    c.bezier((18, 17), (27, 13), (29, 5), hex_rgba("#90d4f7"), hex_rgba("#ffffff"), 2.2, 1.0)
    c.bezier((13, 21), (7, 19), (5, 14), hex_rgba("#67b6e3"), hex_rgba("#e6f9ff"), 1.6, 0.8)
    c.bezier((19, 21), (25, 19), (27, 14), hex_rgba("#67b6e3"), hex_rgba("#e6f9ff"), 1.6, 0.8)
    c.ring(16, 17, 3.5, 5.8, hex_rgba("#c9f5ff"), tilt=0.8, rot=f * 0.6)
    c.disc(16, 17, 2.8, hex_rgba("#ffffff"), hex_rgba("#7be4ff"))
    c.outline(hex_rgba("#162c42"))


def draw_lightning_relic(c: Canvas, f: int) -> None:
    # Twin-Pronged High-Voltage Storm Bolt Talisman
    c.diamond(16, 16, 8.8, 10.6, hex_rgba("#3878db"), hex_rgba("#122b66"))
    c.diamond(16, 16, 6.8, 8.4, hex_rgba("#7be4ff"), hex_rgba("#1c4a9e"))
    c.lightning([(19, 3), (11.5, 14.5), (18.5, 15.5), (12.5, 28)], hex_rgba("#ffffff"), hex_rgba("#ffdf38"), 1.6)
    if f % 2 == 0:
        c.lightning([(5, 10), (10, 14)], hex_rgba("#ffffff"), hex_rgba("#42f0ff"), 0.7)
        c.lightning([(27, 22), (21, 18)], hex_rgba("#ffffff"), hex_rgba("#42f0ff"), 0.7)
    else:
        c.lightning([(26, 9), (21, 14)], hex_rgba("#ffffff"), hex_rgba("#ffe961"), 0.7)
    c.shade_bevel()
    c.outline(hex_rgba("#091636"))


def draw_ice_relic(c: Canvas, f: int) -> None:
    # 8-Point Royal Glacial Snowflake Crown
    c.star(16, 16, 11.5, 8.2, hex_rgba("#ffffff"), hex_rgba("#45c4ff"))
    c.ring(16, 16, 5.2, 6.8, hex_rgba("#c7f7ff"), tilt=1.0)
    c.diamond(16, 16, 4.2, 4.2, hex_rgba("#ffffff"), hex_rgba("#29a3ff") if f % 2 == 0 else hex_rgba("#6be8ff"))
    c.outline(hex_rgba("#09243b"))


def draw_nature_relic(c: Canvas, f: int) -> None:
    # Blooming World-Tree Blossom Relic
    c.bezier((16, 28), (11, 22), (8, 15), hex_rgba("#1a6b24"), hex_rgba("#5ee85e"), 1.9, 1.0)
    c.bezier((16, 28), (21, 22), (24, 15), hex_rgba("#1a6b24"), hex_rgba("#5ee85e"), 1.9, 1.0)
    for k in range(5):
        a = k * (2 * math.pi / 5) + f * 0.15
        c.disc(16 + math.cos(a) * 5.2, 13 + math.sin(a) * 5.2, 3.2, hex_rgba("#ffc4eb"), hex_rgba("#ff5cb8"))
    c.disc(16, 13, 3.0, hex_rgba("#ffffff"), hex_rgba("#ffe86b"))
    c.outline(hex_rgba("#0e290c"))


def draw_shadow_relic(c: Canvas, f: int) -> None:
    # 1-of-1 Void Eclipse Eye + Crown Horns
    c.bezier((9, 11), (6, 6), (9, 3), hex_rgba("#330c5e"), hex_rgba("#9938ff"), 2.0, 0.7)
    c.bezier((23, 11), (26, 6), (23, 3), hex_rgba("#330c5e"), hex_rgba("#9938ff"), 2.0, 0.7)
    c.ring(16, 16, 8.5, 10.8, hex_rgba("#b54aff"), tilt=0.45, rot=-0.35 + f * 0.25)
    c.disc(16, 16, 6.8, hex_rgba("#1c0436"), hex_rgba("#5e14ad"))
    c.diamond(16, 16, 4.8, 3.2, hex_rgba("#e8bdff"), hex_rgba("#9b38ff"))
    c.rect(15, 14, 16, 18, hex_rgba("#070112"))
    c.put(15, 15, hex_rgba("#00f0ff"))
    c.outline(hex_rgba("#0c0217"))


def draw_elemental_core(c: Canvas, f: int) -> None:
    c.ring(16, 16, 9.2, 11.2, hex_rgba("#ffba3b"), tilt=0.5, rot=0.5 + f * 0.35)
    c.ring(16, 16, 9.2, 11.2, hex_rgba("#38e3ff"), tilt=0.5, rot=-0.5 - f * 0.35)
    c.diamond(16, 16, 6.8, 8.6, hex_rgba("#fff6ad"), hex_rgba("#ff6a14"))
    c.outline(hex_rgba("#291003"))


def draw_nature_core(c: Canvas, f: int) -> None:
    # Emerald Seed of Life inside Golden Vine Halo
    c.ring(16, 17, 8.8, 10.6, hex_rgba("#f0c646"), tilt=1.0)
    c.bezier((7, 17), (10, 8), (16, 7), hex_rgba("#7aff78"), hex_rgba("#249e38"), 1.5, 0.8)
    c.bezier((25, 17), (22, 8), (16, 7), hex_rgba("#7aff78"), hex_rgba("#249e38"), 1.5, 0.8)
    c.diamond(16, 17, 5.8, 7.8, hex_rgba("#e3ffbd"), hex_rgba("#23bd44"))
    c.disc(16, 17, 2.4, hex_rgba("#ffffff"), hex_rgba("#ff82d8") if f % 2 == 0 else hex_rgba("#a8ff78"))
    c.shade_bevel()
    c.outline(hex_rgba("#08240c"))


def draw_shadow_core(c: Canvas, f: int) -> None:
    c.diamond(16, 16, 7.5, 10.5, hex_rgba("#e2a8ff"), hex_rgba("#4c1294"))
    c.lightning([(16, 7), (14, 15), (18, 17), (15, 25)], hex_rgba("#ffffff"), hex_rgba("#00f0ff"), 0.75)
    if f % 2 == 0:
        c.put(8, 12, hex_rgba("#00f0ff"))
        c.put(24, 19, hex_rgba("#d96bff"))
    c.outline(hex_rgba("#0e031f"))


def draw_reroll_scroll(c: Canvas, f: int) -> None:
    # Royal Arcane Parchment with Golden Roller Caps & Glowing Seal
    c.rect(7, 6, 24, 25, hex_rgba("#cfa76e"))
    c.rect(8, 7, 23, 24, hex_rgba("#fff0cf"))
    # Top & bottom ornate wooden rollers with gold tips
    c.rect(5, 4, 26, 7, hex_rgba("#9c6322"))
    c.rect(4, 5, 6, 6, hex_rgba("#ffdf5e"))
    c.rect(25, 5, 27, 6, hex_rgba("#ffdf5e"))
    c.rect(5, 24, 26, 27, hex_rgba("#9c6322"))
    c.rect(4, 25, 6, 6, hex_rgba("#ffdf5e"))
    c.rect(25, 25, 27, 6, hex_rgba("#ffdf5e"))
    # Glowing arcane reroll glyph in center
    c.disc(16, 15.5, 5.2, hex_rgba("#12396e"), hex_rgba("#0b1f42"))
    c.ring(16, 15.5, 4.0, 5.2, hex_rgba("#38e8ff"), tilt=1.0)
    c.star(16, 15.5, 4.2, 2.2, hex_rgba("#ffffff"), hex_rgba("#5cf2ff") if f % 2 == 0 else hex_rgba("#d466ff"))
    c.outline(hex_rgba("#291807"))


def draw_mana_crystal(c: Canvas, f: int) -> None:
    c.diamond(11, 18, 3.2, 7.0, hex_rgba("#b8f6ff"), hex_rgba("#157ad9"))
    c.diamond(21, 18, 3.2, 7.0, hex_rgba("#b8f6ff"), hex_rgba("#157ad9"))
    c.diamond(16, 15, 4.5, 10.5, hex_rgba("#ffffff"), hex_rgba("#33d6ff") if f % 2 == 0 else hex_rgba("#52e8ff"))
    c.rect(10, 24, 22, 26, hex_rgba("#8da3ba"))
    c.outline(hex_rgba("#081d38"))


def draw_elemental_talisman(c: Canvas, f: int) -> None:
    c.ring(16, 16, 9.5, 12.0, hex_rgba("#ffd954"), tilt=1.0)
    c.disc(16, 16, 9.2, hex_rgba("#5e3d0d"), hex_rgba("#2b1904"))
    c.disc(16, 10, 2.5, hex_rgba("#fff078"), hex_rgba("#ff420d"))  # Fire
    c.disc(22, 16, 2.5, hex_rgba("#c4fbff"), hex_rgba("#1599ff"))  # Water
    c.disc(16, 22, 2.5, hex_rgba("#c9ffad"), hex_rgba("#24b83d"))  # Earth
    c.disc(10, 16, 2.5, hex_rgba("#ffffff"), hex_rgba("#a8e4ff"))  # Air
    c.diamond(16, 16, 3.5, 3.5, hex_rgba("#ffffff"), hex_rgba("#ff4df0") if f % 2 == 0 else hex_rgba("#42f5ff"))
    c.outline(hex_rgba("#241502"))


def draw_storm_core(c: Canvas, f: int) -> None:
    # Beveled Copper-Gold Storm Reactor Coin with Blazing Cobalt Lightning Core
    c.ring(16, 16, 8.8, 11.4, hex_rgba("#ffbd3b"), tilt=1.0)
    c.disc(16, 16, 8.6, hex_rgba("#1a3875"), hex_rgba("#091638"))
    c.ring(16, 16, 6.4, 7.6, hex_rgba("#45d4ff"), tilt=1.0)
    c.lightning([(18, 6), (13, 15), (18.5, 16), (14, 26)], hex_rgba("#ffffff"), hex_rgba("#ffe44d"), 1.3)
    if f % 2 == 0:
        c.put(9, 10, hex_rgba("#70f3ff"))
        c.put(23, 22, hex_rgba("#70f3ff"))
    c.shade_bevel()
    c.outline(hex_rgba("#1c1103"))


def draw_frost_core(c: Canvas, f: int) -> None:
    # Crystalline Glacial Jewel Core inside Ice Hex Ring
    c.ring(16, 16, 7.5, 9.8, hex_rgba("#52c7ff"), tilt=1.0)
    c.star(16, 16, 10.5, 6.2, hex_rgba("#ffffff"), hex_rgba("#269eff"))
    c.diamond(16, 16, 5.2, 6.8, hex_rgba("#ffffff"), hex_rgba("#7befff") if f % 2 == 0 else hex_rgba("#38c0ff"))
    c.shade_bevel()
    c.outline(hex_rgba("#061e36"))


# ===========================================================================
# 4. UNSTABLE SMP — 6 Sci-Fi Orbital Weapons & Protagonist Token (32x32)
# ===========================================================================
def draw_nuke_rod(c: Canvas, f: int) -> None:
    # Dark gunmetal staff + hazard stripes + blinking crimson nuclear beacon
    c.disc(5, 27, 2.0, hex_rgba("#ff5e38"), hex_rgba("#521212"))
    c.line(5, 27, 22, 10, hex_rgba("#4a4e5e"), 1.8)
    c.line(15, 17, 19, 13, hex_rgba("#ffd229"), 2.1)
    c.line(17, 15, 18, 14, hex_rgba("#171921"), 2.1)
    # Warhead cage & glowing red orbital eye
    c.disc(24, 8, 5.0, hex_rgba("#ff382e"), hex_rgba("#7a0b0b"))
    c.disc(24, 8, 2.8, hex_rgba("#ffffff") if f % 2 == 0 else hex_rgba("#ffae42"), hex_rgba("#ff2626"))
    c.star(24, 8, 6.2, 3.0, hex_rgba("#ffffff"), hex_rgba("#ff5e38"))
    c.outline(hex_rgba("#1c0505"))


def draw_stab_rod(c: Canvas, f: int) -> None:
    # Orbital Vertical Laser Drill Lance (Sculpted Crossguard + Focusing Rings + Laser Tip)
    c.disc(5, 27, 2.0, hex_rgba("#ffe45c"), hex_rgba("#6e4a12"))
    c.line(5, 27, 15, 17, hex_rgba("#2d3245"), 1.65)
    c.line(5, 27, 15, 17, hex_rgba("#7c87a8"), 0.7)
    # Golden orbital crossguard & focusing discs
    c.line(11, 13, 19, 21, hex_rgba("#ffd23b"), 1.4)
    c.ring(19, 13, 3.8, 5.2, hex_rgba("#38e8ff"), tilt=0.6, rot=-0.75)
    c.disc(16.5, 15.5, 2.8, hex_rgba("#ffffff"), hex_rgba("#ffb319"))
    # Intense plasma laser lance beam
    c.line(17, 15, 29, 3, hex_rgba("#ff9119") if f % 2 == 0 else hex_rgba("#38e8ff"), 1.8)
    c.line(17, 15, 29, 3, hex_rgba("#ffffff"), 0.85)
    c.star(24, 8, 4.2, 2.0, hex_rgba("#ffffff"), hex_rgba("#ffe45c"))
    c.shade_bevel()
    c.outline(hex_rgba("#1f1604"))


def draw_dogs_rod(c: Canvas, f: int) -> None:
    # Cyber-Wolf Pack Scepter
    c.line(5, 27, 20, 12, hex_rgba("#22495e"), 1.55)
    c.line(5, 27, 20, 12, hex_rgba("#73e0ff"), 0.7)
    # Sculpted wolf head crest with pointed ears & glowing blue eyes
    c.disc(23, 9, 4.5, hex_rgba("#d9f6ff"), hex_rgba("#388db3"))
    c.line(20, 6, 18, 2, hex_rgba("#e6faff"), 1.2)
    c.line(25, 6, 26, 2, hex_rgba("#e6faff"), 1.2)
    c.line(25, 10, 29, 10, hex_rgba("#b8edff"), 1.4)
    c.put(24, 8, hex_rgba("#00f7ff") if f % 2 == 0 else hex_rgba("#ffffff"))
    c.put(22, 8, hex_rgba("#00f7ff"))
    c.outline(hex_rgba("#08222e"))


def draw_chunk_rod(c: Canvas, f: int) -> None:
    # Antimatter Chunk-Eater Singularity Beacon
    c.rect(7, 7, 24, 24, hex_rgba("#241236"))
    c.rect(9, 9, 22, 22, hex_rgba("#0c0417"))
    c.ring(16, 16, 6.2, 8.2, hex_rgba("#ff4dff"), tilt=1.0)
    c.disc(16, 16, 4.8, hex_rgba("#ffffff") if f % 2 == 0 else hex_rgba("#d24dff"), hex_rgba("#7a0eb5"))
    # Corner stabilizer claws
    for cx, cy in ((6, 6), (25, 6), (6, 25), (25, 25)):
        c.disc(cx, cy, 2.0, hex_rgba("#ffe45c"), hex_rgba("#9c42ff"))
    c.outline(hex_rgba("#12031f"))


def draw_stasis_rod(c: Canvas, f: int) -> None:
    # Ender Stasis Anchor Wand
    c.line(5, 27, 19, 13, hex_rgba("#192966"), 1.5)
    c.line(5, 27, 19, 13, hex_rgba("#6ba4ff"), 0.75)
    # Twin curved stasis prongs cradling hovering End Crystal
    c.bezier((17, 14), (15, 7), (20, 4), hex_rgba("#9ec2ff"), hex_rgba("#427bff"), 1.1, 0.7)
    c.bezier((19, 15), (26, 17), (28, 11), hex_rgba("#9ec2ff"), hex_rgba("#427bff"), 1.1, 0.7)
    dy = -0.6 if f % 2 == 0 else 0.6
    c.diamond(23.5, 8.5 + dy, 3.6, 4.8, hex_rgba("#ffffff"), hex_rgba("#e352ff"))
    c.outline(hex_rgba("#070d2e"))


# ===========================================================================
# 4B. BOW PULLING STATES & ORBITAL ROD CAST STATES (Dynamic 1.21.4+ Variants)
# ===========================================================================
def _draw_bow_stage(c: Canvas, f: int, pull: int) -> None:
    # pull 0=light, 1=mid, 2=full charged storm bow
    sx = 15 + pull * 2  # string pull x
    ax = 14 - pull * 2  # arrow nock x
    c.bezier((21, 3), (6, 8), (6, 16), hex_rgba("#ffdf47"), hex_rgba("#2a75d6"), 1.7, 1.5)
    c.bezier((6, 16), (6, 24), (21, 29), hex_rgba("#2a75d6"), hex_rgba("#ffdf47"), 1.5, 1.7)
    c.disc(7.5, 16.0, 2.6, hex_rgba("#ffffff"), hex_rgba("#38e3ff"))
    c.line(21, 4, sx, 16, hex_rgba("#a8faff"), 0.6)
    c.line(sx, 16, 21, 28, hex_rgba("#a8faff"), 0.6)
    c.line(ax, 16, 28 - pull, 16, hex_rgba("#ffe45c"), 0.95)
    c.diamond(28 - pull, 16, 2.8 + pull * 0.4, 2.1 + pull * 0.3, hex_rgba("#ffffff"),
              hex_rgba("#ffea61") if pull == 2 else hex_rgba("#38e3ff"))
    if pull >= 1 or f % 2 == 0:
        c.lightning([(24, 11), (26, 14), (29, 13)], hex_rgba("#ffffff"), hex_rgba("#42e9ff"), 0.65)
    if pull == 2:
        c.star(27, 16, 4.5, 2.2, hex_rgba("#ffffff"), hex_rgba("#ffe45c"))
    c.shade_bevel()
    c.outline(hex_rgba("#0b1838"))


def _draw_cast_rod_overlay(c: Canvas, base_fn: Callable[[Canvas, int], None], f: int, glow_c: RGBA) -> None:
    base_fn(c, f)
    # Glowing retracted plasma tether trail along tip
    c.bezier((24, 8), (27, 14), (25, 24), glow_c, hex_rgba("#ffffff"), 0.7, 0.4)


# ===========================================================================
# 4C. HORROR SMP — 6 Cursed Relics (CMD 4001-4006, 32x32 8-Frame Animated)
# ===========================================================================
def draw_cursed_lantern(c: Canvas, f: int) -> None:
    # Dark-Iron Spectral Cage Lantern with pulsing Soul/Blood flame
    c.ring(16, 5, 2.2, 3.6, hex_rgba("#6e788a"), tilt=1.0)
    c.rect(10, 8, 22, 10, hex_rgba("#2b2e3b"))
    c.rect(10, 25, 22, 27, hex_rgba("#2b2e3b"))
    c.rect(10, 10, 11, 25, hex_rgba("#3c4052"))
    c.rect(21, 10, 22, 25, hex_rgba("#3c4052"))
    # Pulsing ectoplasmic cyan / nightmare crimson core
    pulse = 0.5 + 0.5 * math.sin(f * math.pi / 4.0)
    flame = lerp_rgba(hex_rgba("#1cd6ff"), hex_rgba("#ff2659"), pulse * 0.6)
    c.rect(12, 11, 20, 24, hex_rgba("#0c1824"))
    c.disc(16, 18.5, 4.2, hex_rgba("#ffffff"), flame)
    c.diamond(16, 15, 2.8, 4.2, hex_rgba("#ffffff"), hex_rgba("#4ef2ff"))
    c.put(8, 12 + (f % 4), hex_rgba("#4ef2ff"))
    c.put(24, 21 - (f % 4), hex_rgba("#ff4d79"))
    c.shade_bevel()
    c.outline(hex_rgba("#090b12"))


def draw_bloodletter_blade(c: Canvas, f: int) -> None:
    # Serrated Abyssal Crimson Greatsword
    c.disc(5, 27, 2.1, hex_rgba("#ff3352"), hex_rgba("#470614"))
    c.line(5, 27, 11, 21, hex_rgba("#301018"), 1.6)
    c.line(8, 14, 18, 24, hex_rgba("#b8954d"), 1.7)
    c.disc(13, 19, 2.2, hex_rgba("#ffffff"), hex_rgba("#ff1c42"))
    # Broad crimson-obsidian serrated blade
    c.line(13, 19, 28, 4, hex_rgba("#520819"), 2.8)
    c.line(14, 18, 28, 4, hex_rgba("#c9143b"), 1.6)
    pulse = hex_rgba("#ff9eb2") if (f % 4 < 2) else hex_rgba("#ff2952")
    c.line(14, 18, 26, 6, pulse, 0.75)
    c.put(22, 16 + (f % 3), hex_rgba("#ff2449"))
    c.shade_bevel()
    c.outline(hex_rgba("#1f0208"))


def draw_phantom_totem(c: Canvas, f: int) -> None:
    # Spectral Bone-Gold Wraith Idol with crimson glowing eyes
    c.bezier((11, 14), (4, 11), (3, 18), hex_rgba("#e8d399"), hex_rgba("#6e5324"), 1.9, 1.0)
    c.bezier((21, 14), (28, 11), (29, 18), hex_rgba("#e8d399"), hex_rgba("#6e5324"), 1.9, 1.0)
    c.disc(16, 12, 5.2, hex_rgba("#fff0c7"), hex_rgba("#8c6b32"))
    c.rect(12, 16, 20, 27, hex_rgba("#d9be79"))
    c.rect(13, 18, 19, 25, hex_rgba("#4d0d2e"))
    eye = hex_rgba("#ff1e4d") if f % 2 == 0 else hex_rgba("#4ef2ff")
    c.put(14, 11, eye)
    c.put(18, 11, eye)
    c.diamond(16, 21, 2.6, 3.0, hex_rgba("#ffffff"), hex_rgba("#bd42ff"))
    c.shade_bevel()
    c.outline(hex_rgba("#1c1104"))


def draw_nightmare_crown(c: Canvas, f: int) -> None:
    # Spiked Abyssal Warden Helmet Mask
    c.disc(16, 17, 8.8, hex_rgba("#2c1836"), hex_rgba("#12071a"))
    # Horns & Crown Spikes
    c.bezier((9, 11), (5, 5), (9, 2), hex_rgba("#7a1b38"), hex_rgba("#ff2e63"), 1.8, 0.7)
    c.bezier((23, 11), (27, 5), (23, 2), hex_rgba("#7a1b38"), hex_rgba("#ff2e63"), 1.8, 0.7)
    c.diamond(16, 7, 2.4, 4.2, hex_rgba("#ffd266"), hex_rgba("#ff2659"))
    # Glowing horror visor eyes
    visor = hex_rgba("#ff3366") if (f % 4 < 2) else hex_rgba("#ff99b8")
    c.line(11, 16, 14, 17, visor, 0.9)
    c.line(21, 16, 18, 17, visor, 0.9)
    c.line(12, 22, 20, 22, hex_rgba("#9c7aa8"), 0.8)
    c.shade_bevel()
    c.outline(hex_rgba("#09020d"))


def draw_sanity_elixir(c: Canvas, f: int) -> None:
    # Luminous Cyan-Emerald Apothecary Elixir Vial
    c.rect(13, 4, 19, 7, hex_rgba("#b57e3b"))
    c.rect(14, 7, 18, 10, hex_rgba("#d9f6ff"))
    c.disc(16, 19, 7.6, hex_rgba("#b0efff"), hex_rgba("#2f5878"))
    swirl = lerp_rgba(hex_rgba("#00f7ff"), hex_rgba("#4dff9e"), 0.5 + 0.5 * math.sin(f * math.pi / 4.0))
    c.disc(16, 20, 5.8, hex_rgba("#ffffff"), swirl)
    c.star(15, 19, 3.0, 1.5, hex_rgba("#ffffff"), hex_rgba("#78ffff"))
    c.put(18, 15 - (f % 3), hex_rgba("#ffffff"))
    c.shade_bevel()
    c.outline(hex_rgba("#072230"))


def draw_void_whispers_tome(c: Canvas, f: int) -> None:
    # Abyssal Grimoire with Eldritch Eye & Violet Energy
    c.rect(6, 5, 25, 27, hex_rgba("#2b1045"))
    c.rect(8, 6, 24, 26, hex_rgba("#47176e"))
    c.rect(6, 5, 9, 27, hex_rgba("#d4a43b"))
    c.rect(23, 5, 25, 7, hex_rgba("#ffd85e"))
    c.rect(23, 25, 25, 27, hex_rgba("#ffd85e"))
    c.diamond(17, 16, 5.5, 3.8, hex_rgba("#e8b8ff"), hex_rgba("#8e24ff"))
    c.disc(17, 16, 1.8, hex_rgba("#ff2659") if f % 2 == 0 else hex_rgba("#00f0ff"), hex_rgba("#120224"))
    c.put(12 + (f % 4), 10, hex_rgba("#00f0ff"))
    c.shade_bevel()
    c.outline(hex_rgba("#10021c"))


def draw_orbital_stick_cannon(c: Canvas, f: int) -> None:
    # Sleek Titanium-Gold Orbital Plasma Rail-Cannon Staff with Pulsing Crimson Tip
    c.line(4, 28, 22, 10, hex_rgba("#2b2e3b"), 2.4)
    c.line(4, 28, 22, 10, hex_rgba("#7a829e"), 1.0)
    # Golden emitter rings along shaft
    c.line(9, 21, 11, 23, hex_rgba("#ffd23b"), 1.4)
    c.line(15, 15, 17, 17, hex_rgba("#ffd23b"), 1.4)
    # Twin stabilizing rail fins & glowing plasma muzzle
    c.line(21, 11, 25, 4, hex_rgba("#ff3b29"), 1.3)
    c.line(21, 11, 28, 7, hex_rgba("#ff3b29"), 1.3)
    pulse = hex_rgba("#ffe45c") if (f % 4 < 2) else hex_rgba("#ff3b29")
    c.diamond(25, 7, 3.8, 3.8, hex_rgba("#ffffff"), pulse)
    c.star(25, 7, 5.2, 2.2, hex_rgba("#ffffff"), hex_rgba("#ff7a45"))
    c.put(28 - (f % 3), 4 + (f % 3), hex_rgba("#ffe45c"))
    c.shade_bevel()
    c.outline(hex_rgba("#140409"))


def draw_protagonist_token(c: Canvas, f: int) -> None:
    # Angel-Winged Golden Overdrive Star Emblem
    c.bezier((12, 16), (5, 11), (3, 4), hex_rgba("#fff099"), hex_rgba("#ff5cc8"), 2.0, 0.9)
    c.bezier((20, 16), (27, 11), (29, 4), hex_rgba("#fff099"), hex_rgba("#ff5cc8"), 2.0, 0.9)
    c.bezier((12, 20), (6, 19), (4, 14), hex_rgba("#ffd23b"), hex_rgba("#ff8ce0"), 1.5, 0.7)
    c.bezier((20, 20), (26, 19), (28, 14), hex_rgba("#ffd23b"), hex_rgba("#ff8ce0"), 1.5, 0.7)
    c.ring(16, 16, 6.2, 7.6, hex_rgba("#ff66c4"), tilt=1.0)
    c.star(16, 16, 7.8, 4.5, hex_rgba("#ffffff"), hex_rgba("#ffe44d") if f % 2 == 0 else hex_rgba("#ff75d8"))
    c.outline(hex_rgba("#2b071c"))


# ===========================================================================
# 5. Animated 3D Material Atlas Tiles (32x32 / 32x128 for 3D Model Elements)
# ===========================================================================
def _draw_mat_tile(c: Canvas, f: int, base: RGBA, hi: RGBA, vein: RGBA, mode: str) -> None:
    for y in range(32):
        for x in range(32):
            # Directional brushed metallic / forged mineral sheen (no busy checkerboard/plaid!)
            sheen = max(0.0, min(1.0, (x * 0.65 + y * 0.35) / 42.0))
            micro = ((x * 7 + y * 13) % 5) / 20.0
            col = lerp_rgba(base, hi, sheen * 0.55 + micro)

            # Crisp 3D beveled metallic edge + subtle corner rivets on plates
            if x in (0, 31) or y in (0, 31):
                col = brighten(col, 0.28) if (x == 0 or y == 0) else darken(col, 0.62)
            elif x in (1, 30) or y in (1, 30):
                col = darken(col, 0.78)

            # Sleek animated effects per material class
            if mode == "magma" and ((x + y + f * 3) % 14 < 2 or abs(x - y - f * 2) % 19 == 0):
                col = lerp_rgba(vein, hex_rgba("#ffffff"), 0.35 if f % 2 == 0 else 0.12)
            elif mode == "lightning" and (abs((x - y * 1.3 + f * 4) % 15) < 1.6):
                col = brighten(vein, 0.45)
            elif mode == "void":
                d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5
                if abs((d - f * 2.2) % 9.0) < 1.2:
                    col = lerp_rgba(vein, hex_rgba("#ffffff"), 0.25)
            elif mode == "water" and (abs(math.sin((x + f * 4) * 0.38) * 3.5 + (y % 11) - 5.5) < 1.2):
                col = lerp_rgba(col, vein, 0.65)
            elif mode == "crystal":
                # Smooth diagonal specular shine + corner rivets + pulsing rune center dot
                if abs((x + y) - (14 + f * 6)) <= 2:
                    col = lerp_rgba(col, vein, 0.35)
                elif (x in (4, 27) and y in (4, 27)):
                    col = darken(base, 0.5)
                elif 14 <= x <= 17 and 14 <= y <= 17 and (x + y) % 2 == (f % 2):
                    col = lerp_rgba(col, vein, 0.5)
            elif mode == "hazard" and ((x + y + f * 2) % 10 < 4 and 6 <= y <= 25):
                col = vein
            c.put(x, y, col)


MATERIAL_DEFS: dict[str, tuple[str, str, str, str]] = {
    "mat_gold": ("#b87c18", "#ffe46b", "#fff7b8", "crystal"),
    "mat_obsidian": ("#151024", "#31274d", "#7454b5", "crystal"),
    "mat_fire": ("#7a1800", "#cf3708", "#ffd447", "magma"),
    "mat_water": ("#063a66", "#1487c9", "#8cf9ff", "water"),
    "mat_earth": ("#1b3320", "#2f6b36", "#8aff66", "crystal"),
    "mat_air": ("#8cc4e8", "#dcf5ff", "#ffffff", "water"),
    "mat_lightning": ("#15306b", "#2a75d6", "#78f8ff", "lightning"),
    "mat_ice": ("#1b79b8", "#7ae5ff", "#ffffff", "crystal"),
    "mat_nature": ("#175e21", "#3ec44e", "#ff96d9", "crystal"),
    "mat_void": ("#140429", "#5c17ad", "#00f0ff", "void"),
    "mat_crimson": ("#590922", "#d91c4e", "#ff99b8", "magma"),
    "mat_nuke": ("#2b2e3b", "#5c6075", "#ff3b29", "hazard"),
    "mat_blood": ("#3b0310", "#8f0b29", "#ff385c", "magma"),
    "mat_ectoplasm": ("#092630", "#197a8c", "#4ef2ff", "water"),
}


ITEM_DRAWERS: dict[str, Callable[[Canvas, int], None]] = {
    "hog_celestial": draw_hog_celestial,
    "hog_time": draw_hog_time,
    "hog_reality": draw_hog_reality,
    "hog_matter": draw_hog_matter,
    "hog_telekinesis": draw_hog_telekinesis,
    "hog_speed": draw_hog_speed,
    "hog_heat_vision": draw_hog_heat_vision,
    "hog_void": draw_hog_void,
    "hog_electro": draw_hog_electro,
    "fire_relic": draw_fire_relic,
    "water_relic": draw_water_relic,
    "earth_relic": draw_earth_relic,
    "air_relic": draw_air_relic,
    "lightning_relic": draw_lightning_relic,
    "ice_relic": draw_ice_relic,
    "nature_relic": draw_nature_relic,
    "shadow_relic": draw_shadow_relic,
    "elemental_core": draw_elemental_core,
    "nature_core": draw_nature_core,
    "shadow_core": draw_shadow_core,
    "reroll_scroll": draw_reroll_scroll,
    "mana_crystal": draw_mana_crystal,
    "elemental_talisman": draw_elemental_talisman,
    "storm_core": draw_storm_core,
    "frost_core": draw_frost_core,
    "inferno_edge": draw_inferno_edge,
    "tidal_trident": draw_tidal_trident,
    "tectonic_hammer": draw_tectonic_hammer,
    "stormcaller_bow": draw_stormcaller_bow,
    "stormcaller_bow_pulling_0": lambda c, f: _draw_bow_stage(c, f, 0),
    "stormcaller_bow_pulling_1": lambda c, f: _draw_bow_stage(c, f, 1),
    "stormcaller_bow_pulling_2": lambda c, f: _draw_bow_stage(c, f, 2),
    "abyssal_scythe": draw_abyssal_scythe,
    "nuke_rod": draw_nuke_rod,
    "nuke_rod_cast": lambda c, f: _draw_cast_rod_overlay(c, draw_nuke_rod, f, hex_rgba("#ff3b29")),
    "stab_rod": draw_stab_rod,
    "stab_rod_cast": lambda c, f: _draw_cast_rod_overlay(c, draw_stab_rod, f, hex_rgba("#ffe45c")),
    "dogs_rod": draw_dogs_rod,
    "dogs_rod_cast": lambda c, f: _draw_cast_rod_overlay(c, draw_dogs_rod, f, hex_rgba("#00f7ff")),
    "chunk_rod": draw_chunk_rod,
    "stasis_rod": draw_stasis_rod,
    "stasis_rod_cast": lambda c, f: _draw_cast_rod_overlay(c, draw_stasis_rod, f, hex_rgba("#e352ff")),
    "orbital_stick_cannon": draw_orbital_stick_cannon,
    "protagonist_token": draw_protagonist_token,
    "cursed_lantern": draw_cursed_lantern,
    "bloodletter_blade": draw_bloodletter_blade,
    "phantom_totem": draw_phantom_totem,
    "nightmare_crown": draw_nightmare_crown,
    "sanity_elixir": draw_sanity_elixir,
    "void_whispers_tome": draw_void_whispers_tome,
}


def build_item_png(model_id: str) -> tuple[bytes, dict]:
    fn = ITEM_DRAWERS[model_id]
    png = render_animated(fn, frames=8)
    mcmeta = {"animation": {"frametime": 2, "interpolate": True}}
    return png, mcmeta


def build_material_png(mat_id: str) -> tuple[bytes, dict]:
    base_h, hi_h, vein_h, mode = MATERIAL_DEFS[mat_id]
    base, hi, vein = hex_rgba(base_h), hex_rgba(hi_h), hex_rgba(vein_h)
    png = render_animated(lambda c, f: _draw_mat_tile(c, f, base, hi, vein, mode), frames=8)
    mcmeta = {"animation": {"frametime": 2, "interpolate": True}}
    return png, mcmeta
