#!/usr/bin/env python3
"""
Builds the CyberCraft Server Resource Pack (Minecraft 1.21.4 - 1.21.11, pack_format 75)
with procedural 16x16 RGBA pixel-art textures, 1.21.4+ `assets/minecraft/items/*.json`
range_dispatch selectors, and pre-1.21.4 legacy model overrides.

Zero external Python dependencies (uses stdlib struct/zlib/zipfile/hashlib/json).
"""

from __future__ import annotations

import hashlib
import json
import struct
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC_DIR = ROOT / "resource-pack-src"
OUT_DIR = ROOT / "server" / "resource-pack"
OUT_ZIP = OUT_DIR / "cybercraft-pack.zip"
OUT_SHA1 = OUT_DIR / "cybercraft-pack.sha1"

RGBA = tuple[int, int, int, int]
T: RGBA = (0, 0, 0, 0)


def hex_rgba(h: str, a: int = 255) -> RGBA:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def encode_png(width: int, height: int, rows: list[list[RGBA]]) -> bytes:
    raw = bytearray()
    for row in rows:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = __import__("zlib").crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    import zlib
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 9)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


def render_grid(pattern: list[str], palette: dict[str, RGBA]) -> bytes:
    assert len(pattern) == 16 and all(len(r) == 16 for r in pattern)
    rows = [[palette.get(ch, T) for ch in row] for row in pattern]
    return encode_png(16, 16, rows)


def render_pack_icon() -> bytes:
    rows: list[list[RGBA]] = []
    for y in range(64):
        row: list[RGBA] = []
        for x in range(64):
            dx, dy = abs(x - 31.5), abs(y - 31.5)
            d = (dx * dx + dy * dy) ** 0.5
            if dx > 29 or dy > 29:
                row.append(hex_rgba("#0c1022"))
            elif d < 10:
                row.append(hex_rgba("#ffe478"))
            elif d < 16:
                row.append(hex_rgba("#00f0ff"))
            elif d < 22:
                row.append(hex_rgba("#ff36c6"))
            else:
                bg = "#131936" if ((x + y) % 8 < 4) else "#182044"
                row.append(hex_rgba(bg))
        rows.append(row)
    return encode_png(64, 64, rows)


# ---------------------------------------------------------------------------
# 16x16 Pixel-Art Templates
# ---------------------------------------------------------------------------
ORB_PATTERN = [
    "................",
    ".....OOOOOO.....",
    "...OOAAAAAAOO...",
    "..OAAABBBBAAAO..",
    ".OAAABCCCCBAAAO.",
    ".OABCCDDDDCCBAO.",
    "OABCDDDGGDDDCBAO",
    "OABCDDGGGGDDCBAO",
    "OABCDDGGGGDDCBAO",
    "OABCDDDGGDDDCBAO",
    ".OABCCDDDDCCBAO.",
    ".OAAABCCCCBAAAO.",
    "..OAAABBBBAAAO..",
    "...OOAAAAAAOO...",
    ".....OOOOOO.....",
    "................",
]

GAUNTLET_PATTERN = [
    "................",
    "....OO.OO.OO....",
    "...OAAOAAOAAO...",
    "...OABOABOABO...",
    "..OCCCCCCCCCCO..",
    "..OCDDDDDDDDCO..",
    "..OCDGGGGGGDCO..",
    "..OCDGGHHGGDCO..",
    "..OCDGGGGGGDCO..",
    "...OCDDDDDDCO...",
    "...OCCCCCCCCO...",
    "....OAAAAAAO....",
    "....OABBBBAO....",
    ".....OAAAAO.....",
    ".....OOOOOO.....",
    "................",
]

SWORD_PATTERN = [
    ".............OOO",
    "............OBCO",
    "...........OBCDO",
    "..........OBCDO.",
    ".........OBCDO..",
    "........OBCDO...",
    ".......OBCDO....",
    "..OO..OBCDO.....",
    "..OAOOBCDO......",
    "...OAAADO.......",
    "...OGGAO........",
    "..OGAOAO........",
    ".OGAO..OO.......",
    "OAAO............",
    "OOO.............",
    "................",
]

TRIDENT_PATTERN = [
    "...........O.O.O",
    "..........OBOBOB",
    "..........OCOCOC",
    "..........ODDDDO",
    "..........OCCCCO",
    ".........OAAAO..",
    "........OAAAO...",
    ".......OAAAO....",
    "......OAAAO.....",
    ".....OAAAO......",
    "....OAAAO.......",
    "...OAAAO........",
    "..OGGGO.........",
    ".OGGGO..........",
    ".OOOO...........",
    "................",
]

HAMMER_PATTERN = [
    "........OOOOOO..",
    ".......OBBBBBBO.",
    "......OBCCCCCCBO",
    "......OBCDDDDCBO",
    "......OBCCCCCCBO",
    ".......OBBBBBBO.",
    "........OOGGO...",
    ".......OAAOO....",
    "......OAAO......",
    ".....OAAO.......",
    "....OAAO........",
    "...OAAO.........",
    "..OAAO..........",
    ".OAGO...........",
    ".OOO............",
    "................",
]

SCYTHE_PATTERN = [
    "......OOOOOOOO..",
    "....OOBCCCCCCBO.",
    "...OBCCCCDDDDCBO",
    "..OBCCDDDOOOOOO.",
    "..OBCDDO........",
    "...OBDO...OO....",
    ".........OAAO...",
    "........OAAO....",
    ".......OAAO.....",
    "......OAAO......",
    ".....OAAO.......",
    "....OAAO........",
    "...OAAO.........",
    "..OGGO..........",
    ".OGGO...........",
    ".OOO............",
]

BOW_PATTERN = [
    ".....OOOO.......",
    "....OBBBO.......",
    "...OBCCBO.......",
    "..OBCD..OO......",
    ".OBC....OAO.....",
    ".OBD....O.AO....",
    "OBC.....O..AO...",
    "OBD.....O..GO...",
    "OBC.....O..AO...",
    ".OBD....O.AO....",
    ".OBC....OAO.....",
    "..OBCD..OO......",
    "...OBCCBO.......",
    "....OBBBO.......",
    ".....OOOO.......",
    "................",
]

ROD_PATTERN = [
    "............OOOO",
    "...........OGGGO",
    "..........OGCCGO",
    "..........OGCCGO",
    ".........OAAAOO.",
    "........OABAO...",
    ".......OABAO....",
    "......OABAO.....",
    ".....OABAO......",
    "....OABAO.......",
    "...OABAO........",
    "..OABAO.........",
    ".OABAO..........",
    ".OAAO...........",
    ".OOO............",
    "................",
]

SCROLL_PATTERN = [
    "................",
    "...OOOOOOOOOO...",
    "..OBBBBBBBBBBO..",
    "..OBCCCCCCCCBO..",
    "..OBCGGGGGGCBO..",
    "..OBCCCCCCCCBO..",
    "..OBCCGGGGCCBO..",
    "..OBCCCCCCCCBO..",
    "..OBCGGGGGGCBO..",
    "..OBCCCCCCCCBO..",
    "..OBBDDDDDDBBO..",
    "...OOOOOOOOOO...",
    "................",
    "................",
    "................",
    "................",
]


def pal(outline: str, a: str, b: str, c: str, d: str, g: str, h: str = "#ffffff") -> dict[str, RGBA]:
    return {
        "O": hex_rgba(outline),
        "A": hex_rgba(a),
        "B": hex_rgba(b),
        "C": hex_rgba(c),
        "D": hex_rgba(d),
        "G": hex_rgba(g),
        "H": hex_rgba(h),
    }


# (custom_model_data, base_minecraft_item, model_id, parent_type, pattern, palette)
CUSTOM_ITEMS: list[tuple[int, str, str, str, list[str], dict[str, RGBA]]] = [
    # --- Hand of God (CyberGodSMP) on NETHER_STAR ---
    (1001, "nether_star", "hog_celestial", "generated", ORB_PATTERN, pal("#2a1604", "#9a4b00", "#df8200", "#ffbe22", "#fff088", "#ffffff")),
    (1002, "nether_star", "hog_time", "generated", GAUNTLET_PATTERN, pal("#04242b", "#0d5f70", "#199cb0", "#38e3ee", "#a6fbff", "#ffd84d")),
    (1003, "nether_star", "hog_reality", "generated", ORB_PATTERN, pal("#2b0536", "#7a1496", "#c42ae0", "#ff66fa", "#7affb2", "#ffffff")),
    (1004, "nether_star", "hog_matter", "generated", GAUNTLET_PATTERN, pal("#15151f", "#3d3d4e", "#69697d", "#a5a5bc", "#df5fff", "#ffffff")),
    (1005, "nether_star", "hog_telekinesis", "generated", ORB_PATTERN, pal("#2c040c", "#7d0b1f", "#c9122e", "#ff3b5c", "#ffa6b8", "#ffffff")),
    (1006, "nether_star", "hog_speed", "generated", ORB_PATTERN, pal("#041c2c", "#0c5685", "#1c9be8", "#5edbff", "#d2f9ff", "#ffffff")),
    (1007, "nether_star", "hog_heat_vision", "generated", ORB_PATTERN, pal("#300800", "#8e1c00", "#e63c00", "#ff841a", "#ffeb4d", "#ffffff")),
    (1008, "nether_star", "hog_void", "generated", ORB_PATTERN, pal("#080312", "#1f0b3d", "#451882", "#7d2fe0", "#170529", "#d59eff")),
    (1009, "nether_star", "hog_electro", "generated", GAUNTLET_PATTERN, pal("#0a1936", "#16408c", "#2d7dff", "#75bcff", "#ffe548", "#ffffff")),

    # --- Protagonist Token (CyberUnstableSMP) on TOTEM_OF_UNDYING ---
    (3006, "totem_of_undying", "protagonist_token", "generated", GAUNTLET_PATTERN, pal("#33051e", "#941455", "#e0247d", "#ff69b4", "#ffe45e", "#ffffff")),

    # --- Elemental SMP Relics & Cores ---
    (2001, "blaze_powder", "fire_relic", "generated", ORB_PATTERN, pal("#330a00", "#9c2200", "#eb4600", "#ff8a14", "#fff05c", "#ffffff")),
    (2002, "heart_of_the_sea", "water_relic", "generated", ORB_PATTERN, pal("#021d33", "#0a4c8a", "#1789e0", "#4cd4ff", "#c7f7ff", "#ffffff")),
    (2003, "emerald_block", "earth_relic", "generated", ORB_PATTERN, pal("#09240b", "#1c6623", "#36ab3e", "#74e870", "#d4ff9c", "#ffffff")),
    (2004, "wind_charge", "air_relic", "generated", ORB_PATTERN, pal("#1b2b36", "#587f99", "#9ac4de", "#d4f1ff", "#ffffff", "#ffffff")),
    (2005, "lightning_rod", "lightning_relic", "generated", ROD_PATTERN, pal("#292000", "#7d6000", "#d9ae00", "#ffe02e", "#ffffb5", "#5cdbff")),
    (2006, "blue_ice", "ice_relic", "generated", ORB_PATTERN, pal("#062336", "#175e8a", "#34a8e8", "#8ae5ff", "#e8fbff", "#ffffff")),
    (2007, "spore_blossom", "nature_relic", "generated", ORB_PATTERN, pal("#0e2b09", "#246e18", "#48b832", "#88f263", "#ff85d8", "#ffffff")),
    (2008, "dragon_egg", "shadow_relic", "generated", ORB_PATTERN, pal("#0b0214", "#29094a", "#58179c", "#9836ff", "#1c0433", "#f0b8ff")),

    (2009, "magma_cream", "elemental_core", "generated", ORB_PATTERN, pal("#2b1502", "#8c3e08", "#e37517", "#ffba3b", "#fff5a8", "#ffffff")),
    (2010, "spore_blossom", "nature_core", "generated", ORB_PATTERN, pal("#0a2910", "#1e6e2d", "#3cc450", "#82fc90", "#e6ff9e", "#ffffff")),
    (2011, "echo_shard", "shadow_core", "generated", ORB_PATTERN, pal("#0c031c", "#2d0b61", "#651fbf", "#ad54ff", "#00e5ff", "#ffffff")),
    (2012, "paper", "reroll_scroll", "generated", SCROLL_PATTERN, pal("#2b1e0c", "#c9a66b", "#ebd29f", "#faecd0", "#29c4ff", "#ffffff")),
    (2013, "prismarine_crystals", "mana_crystal", "generated", ORB_PATTERN, pal("#081d38", "#124c8c", "#1f8ce0", "#61d7ff", "#e0faff", "#ffffff")),
    (2014, "heart_of_the_sea", "elemental_talisman", "generated", GAUNTLET_PATTERN, pal("#2b1c03", "#8a5c0b", "#d99b18", "#ffdf47", "#3df2ff", "#ffffff")),
    (2015, "copper_ingot", "storm_core", "generated", ORB_PATTERN, pal("#241b00", "#735800", "#c99f00", "#ffde24", "#66e8ff", "#ffffff")),
    (2016, "packed_ice", "frost_core", "generated", ORB_PATTERN, pal("#082538", "#176796", "#3bb8f5", "#94ecff", "#ffffff", "#ffffff")),

    # --- Elemental SMP Mythic Weapons ---
    (2021, "netherite_sword", "inferno_edge", "handheld", SWORD_PATTERN, pal("#240700", "#731b00", "#cc3200", "#ff6d14", "#ffcf3d", "#fff6a8")),
    (2022, "trident", "tidal_trident", "handheld", TRIDENT_PATTERN, pal("#021d2b", "#085778", "#129cd1", "#4be4ff", "#bff8ff", "#ffe55e")),
    (2023, "mace", "tectonic_hammer", "handheld", HAMMER_PATTERN, pal("#14210c", "#32571c", "#58992d", "#8ae043", "#d4ff9c", "#66401d")),
    (2024, "bow", "stormcaller_bow", "generated", BOW_PATTERN, pal("#0e1f38", "#204982", "#3a89e8", "#7fd4ff", "#ffe94d", "#d4f1ff")),
    (2025, "netherite_hoe", "abyssal_scythe", "handheld", SCYTHE_PATTERN, pal("#0c0217", "#2b094d", "#5e15a6", "#9f3dff", "#e1adff", "#00f0ff")),

    # --- Unstable SMP Orbital Strike Rods ---
    (3001, "fishing_rod", "nuke_rod", "handheld", ROD_PATTERN, pal("#2e0606", "#8c1515", "#e02b2b", "#ff683b", "#ffe14d", "#ffffff")),
    (3002, "fishing_rod", "stab_rod", "handheld", ROD_PATTERN, pal("#2e1c04", "#8a550b", "#d98f16", "#ffd026", "#fff7a1", "#ffffff")),
    (3003, "fishing_rod", "dogs_rod", "handheld", ROD_PATTERN, pal("#08242e", "#146078", "#229ec4", "#63e0ff", "#e0fbff", "#ffffff")),
    (3004, "armor_stand", "chunk_rod", "handheld", ROD_PATTERN, pal("#26042b", "#6e0f7d", "#bd1ed4", "#ff54fa", "#ffd4ff", "#ffffff")),
    (3005, "fishing_rod", "stasis_rod", "handheld", ROD_PATTERN, pal("#060b29", "#152573", "#2b4ed4", "#6892ff", "#c7e0ff", "#ffffff")),
]


def vanilla_fallback(base_item: str) -> dict:
    if base_item == "bow":
        return {
            "type": "minecraft:condition",
            "property": "minecraft:using_item",
            "on_false": {"type": "minecraft:model", "model": "minecraft:item/bow"},
            "on_true": {
                "type": "minecraft:range_dispatch",
                "property": "minecraft:use_duration",
                "scale": 0.05,
                "fallback": {"type": "minecraft:model", "model": "minecraft:item/bow_pulling_0"},
                "entries": [
                    {"threshold": 0.65, "model": {"type": "minecraft:model", "model": "minecraft:item/bow_pulling_1"}},
                    {"threshold": 0.9, "model": {"type": "minecraft:model", "model": "minecraft:item/bow_pulling_2"}},
                ],
            },
        }
    if base_item == "fishing_rod":
        return {
            "type": "minecraft:condition",
            "property": "minecraft:fishing_rod/cast",
            "on_false": {"type": "minecraft:model", "model": "minecraft:item/fishing_rod"},
            "on_true": {"type": "minecraft:model", "model": "minecraft:item/fishing_rod_cast"},
        }
    if base_item == "trident":
        return {
            "type": "minecraft:select",
            "property": "minecraft:display_context",
            "cases": [
                {
                    "when": ["gui", "ground", "fixed"],
                    "model": {"type": "minecraft:model", "model": "minecraft:item/trident"},
                }
            ],
            "fallback": {
                "type": "minecraft:condition",
                "property": "minecraft:using_item",
                "on_false": {
                    "type": "minecraft:special",
                    "base": "minecraft:item/trident_in_hand",
                    "model": {"type": "minecraft:trident"},
                },
                "on_true": {
                    "type": "minecraft:special",
                    "base": "minecraft:item/trident_throwing",
                    "model": {"type": "minecraft:trident"},
                },
            },
        }
    return {"type": "minecraft:model", "model": f"minecraft:item/{base_item}"}


def main() -> int:
    if SRC_DIR.exists():
        for p in sorted(SRC_DIR.rglob("*"), reverse=True):
            if p.is_file():
                p.unlink()
    SRC_DIR.mkdir(parents=True, exist_ok=True)
    OUT_DIR.mkdir(parents=True, exist_ok=True)

    # 1. pack.mcmeta (supports Minecraft 1.21.4 - 1.21.11 seamlessly)
    mcmeta = {
        "pack": {
            "description": "\u00a7b\u00a7lCYBER\u00a7d\u00a7lCRAFT \u00a77Custom Items (Hand of God, Elemental SMP & Orbital Rods)",
            "pack_format": 75,
            "supported_formats": [46, 75],
            "min_format": [46, 0],
            "max_format": [75, 0],
        }
    }
    (SRC_DIR / "pack.mcmeta").write_text(json.dumps(mcmeta, indent=2) + "\n", encoding="utf-8")
    (SRC_DIR / "pack.png").write_bytes(render_pack_icon())

    # 2. Generate PNG textures, cybercraft item models, and group by base item
    by_base: dict[str, list[tuple[int, str, str]]] = {}
    tex_dir = SRC_DIR / "assets" / "cybercraft" / "textures" / "item"
    mod_dir = SRC_DIR / "assets" / "cybercraft" / "models" / "item"
    items_dir = SRC_DIR / "assets" / "minecraft" / "items"
    legacy_mod_dir = SRC_DIR / "assets" / "minecraft" / "models" / "item"
    tex_dir.mkdir(parents=True, exist_ok=True)
    mod_dir.mkdir(parents=True, exist_ok=True)
    items_dir.mkdir(parents=True, exist_ok=True)
    legacy_mod_dir.mkdir(parents=True, exist_ok=True)

    for cmd, base_item, model_id, parent_type, pattern, palette in CUSTOM_ITEMS:
        (tex_dir / f"{model_id}.png").write_bytes(render_grid(pattern, palette))
        model_json = {
            "parent": f"minecraft:item/{parent_type}",
            "textures": {
                "layer0": f"cybercraft:item/{model_id}"
            },
        }
        (mod_dir / f"{model_id}.json").write_text(json.dumps(model_json, indent=2) + "\n", encoding="utf-8")
        by_base.setdefault(base_item, []).append((cmd, model_id, parent_type))

    # 3. Emit 1.21.4+ `assets/minecraft/items/<base>.json` AND pre-1.21.4 legacy overrides
    for base_item, variants in by_base.items():
        variants_sorted = sorted(variants, key=lambda v: v[0])
        entries = []
        overrides = []
        for idx, (cmd, model_id, _) in enumerate(variants_sorted):
            entries.append({
                "threshold": cmd,
                "model": {
                    "type": "minecraft:model",
                    "model": f"cybercraft:item/{model_id}",
                },
            })
            overrides.append({
                "predicate": {"custom_model_data": cmd},
                "model": f"cybercraft:item/{model_id}",
            })
            # Cap contiguous runs cleanly if next CMD isn't adjacent
            next_cmd = variants_sorted[idx + 1][0] if idx + 1 < len(variants_sorted) else None
            if next_cmd is None or next_cmd > cmd + 1:
                entries.append({
                    "threshold": cmd + 1,
                    "model": vanilla_fallback(base_item),
                })

        item_def = {
            "model": {
                "type": "minecraft:range_dispatch",
                "property": "minecraft:custom_model_data",
                "index": 0,
                "fallback": vanilla_fallback(base_item),
                "entries": entries,
            }
        }
        (items_dir / f"{base_item}.json").write_text(json.dumps(item_def, indent=2) + "\n", encoding="utf-8")

        legacy_parent = "minecraft:item/handheld" if any(v[2] == "handheld" for v in variants_sorted) else "minecraft:item/generated"
        legacy_def = {
            "parent": legacy_parent,
            "textures": {"layer0": f"minecraft:item/{base_item}"},
            "overrides": overrides,
        }
        (legacy_mod_dir / f"{base_item}.json").write_text(json.dumps(legacy_def, indent=2) + "\n", encoding="utf-8")

    # 4. Deterministic zip build + SHA1
    with zipfile.ZipFile(OUT_ZIP, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        for path in sorted(SRC_DIR.rglob("*")):
            if path.is_file():
                rel = path.relative_to(SRC_DIR).as_posix()
                zi = zipfile.ZipInfo(rel, date_time=(2026, 12, 1, 0, 0, 0))
                zi.compress_type = zipfile.ZIP_DEFLATED
                zf.writestr(zi, path.read_bytes())

    sha1 = hashlib.sha1(OUT_ZIP.read_bytes()).hexdigest()
    OUT_SHA1.write_text(sha1 + "\n", encoding="utf-8")

    readme = (
        "CyberCraft Custom Resource Pack (Minecraft 1.21.4 - 1.21.11)\n"
        "=============================================================\n"
        f"File: cybercraft-pack.zip\nSHA1: {sha1}\n"
        f"Custom models: {len(CUSTOM_ITEMS)} textures (Hand of God, Elemental SMP, Unstable SMP)\n\n"
        "Option 1 (Automatic Server Push via Host / MC-Packs / GitHub Release):\n"
        "  Upload cybercraft-pack.zip to any direct HTTPS host (e.g. https://mc-packs.net or GitHub Releases)\n"
        "  and run in-game/console:\n"
        f"    /cyberpack seturl <direct-zip-url> {sha1}\n"
        "  Or edit plugins/CyberBootstrap/config.yml (`resource-pack.url`) or server.properties.\n\n"
        "Option 2 (VPS / Dedicated Multi-Port Host - Built-in HTTP Server):\n"
        "  In plugins/CyberBootstrap/config.yml set:\n"
        "    resource-pack.built-in-http.enabled: true\n"
        "    resource-pack.built-in-http.port: 31605   (forward this TCP port)\n"
        '    resource-pack.built-in-http.public-host: "play.yourdomain.com"\n'
        "  Then run /cyberpack reload (or restart). Players are prompted automatically on join!\n\n"
        "Option 3 (Local / Offline Player Install):\n"
        "  Copy cybercraft-pack.zip into your .minecraft/resourcepacks/ folder and enable it in Options.\n"
    )
    (OUT_DIR / "README.txt").write_text(readme, encoding="utf-8")

    props_path = ROOT / "server" / "server.properties"
    if props_path.exists():
        import re
        txt = props_path.read_text(encoding="utf-8")
        if "resource-pack-sha1=" in txt:
            txt = re.sub(r"(?m)^resource-pack-sha1=.*$", f"resource-pack-sha1={sha1}", txt)
            props_path.write_text(txt, encoding="utf-8")

    print(f"Built {OUT_ZIP} ({OUT_ZIP.stat().st_size} bytes, {len(CUSTOM_ITEMS)} custom items, sha1={sha1})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
