#!/usr/bin/env python3
"""
Builds the CyberCraft Server Resource Pack (Minecraft 1.21.4 - 1.21.11, pack_format 75)
featuring:
  - Bespoke 128x128 cosmic gauntlet pack emblem (`tools/assets/pack.png`)
  - 36 unique 32x32 4-frame animated sprite sheets + `.mcmeta` (`tools/rp_art.py`)
  - 12 animated 32x32 3D material textures (`mat_*.png` + `.mcmeta`)
  - 36 multi-element glowing 3D Blockbench-style `_3d.json` models (`tools/rp_models3d.py`)
  - 1.21.4+ `display_context` split: crisp animated 32x32 sprites in `gui`,
    full sculpted glowing 3D models in 1st/3rd person hand, ground & item frames.

Zero external Python dependencies (uses stdlib only) for 100% deterministic CI builds.
"""

from __future__ import annotations

import hashlib
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TOOLS_DIR = Path(__file__).resolve().parent
if str(TOOLS_DIR) not in sys.path:
    sys.path.insert(0, str(TOOLS_DIR))

import rp_art
import rp_models3d

SRC_DIR = ROOT / "resource-pack-src"
PACK_ICON_ASSET = TOOLS_DIR / "assets" / "pack.png"
OUT_DIR = ROOT / "server" / "resource-pack"
OUT_ZIP = OUT_DIR / "cybercraft-pack.zip"
OUT_SHA1 = OUT_DIR / "cybercraft-pack.sha1"

# (custom_model_data, base_minecraft_item, model_id, gui_parent_type)
CUSTOM_ITEMS: list[tuple[int, str, str, str]] = [
    # --- Hand of God (CyberGodSMP) on NETHER_STAR ---
    (1001, "nether_star", "hog_celestial", "generated"),
    (1002, "nether_star", "hog_time", "generated"),
    (1003, "nether_star", "hog_reality", "generated"),
    (1004, "nether_star", "hog_matter", "generated"),
    (1005, "nether_star", "hog_telekinesis", "generated"),
    (1006, "nether_star", "hog_speed", "generated"),
    (1007, "nether_star", "hog_heat_vision", "generated"),
    (1008, "nether_star", "hog_void", "generated"),
    (1009, "nether_star", "hog_electro", "generated"),

    # --- Protagonist Token (CyberUnstableSMP) on TOTEM_OF_UNDYING ---
    (3006, "totem_of_undying", "protagonist_token", "generated"),

    # --- Elemental SMP Relics & Cores ---
    (2001, "blaze_powder", "fire_relic", "generated"),
    (2002, "heart_of_the_sea", "water_relic", "generated"),
    (2003, "emerald_block", "earth_relic", "generated"),
    (2004, "wind_charge", "air_relic", "generated"),
    (2005, "lightning_rod", "lightning_relic", "generated"),
    (2006, "blue_ice", "ice_relic", "generated"),
    (2007, "spore_blossom", "nature_relic", "generated"),
    (2008, "dragon_egg", "shadow_relic", "generated"),

    (2009, "magma_cream", "elemental_core", "generated"),
    (2010, "spore_blossom", "nature_core", "generated"),
    (2011, "echo_shard", "shadow_core", "generated"),
    (2012, "paper", "reroll_scroll", "generated"),
    (2013, "prismarine_crystals", "mana_crystal", "generated"),
    (2014, "heart_of_the_sea", "elemental_talisman", "generated"),
    (2015, "copper_ingot", "storm_core", "generated"),
    (2016, "packed_ice", "frost_core", "generated"),

    # --- Elemental SMP Mythic Weapons ---
    (2021, "netherite_sword", "inferno_edge", "handheld"),
    (2022, "trident", "tidal_trident", "handheld"),
    (2023, "mace", "tectonic_hammer", "handheld"),
    (2024, "bow", "stormcaller_bow", "generated"),
    (2025, "netherite_hoe", "abyssal_scythe", "handheld"),

    # --- Unstable SMP Orbital Strike Rods & Stick Cannon ---
    (3001, "fishing_rod", "nuke_rod", "handheld"),
    (3002, "fishing_rod", "stab_rod", "handheld"),
    (3003, "fishing_rod", "dogs_rod", "handheld"),
    (3004, "armor_stand", "chunk_rod", "handheld"),
    (3005, "fishing_rod", "stasis_rod", "handheld"),
    (3007, "stick", "orbital_stick_cannon", "handheld"),

    # --- Horror SMP Cursed Relics (CMD 4001-4006) ---
    (4001, "soul_lantern", "cursed_lantern", "generated"),
    (4002, "netherite_sword", "bloodletter_blade", "handheld"),
    (4003, "totem_of_undying", "phantom_totem", "generated"),
    (4004, "carved_pumpkin", "nightmare_crown", "generated"),
    (4005, "amethyst_shard", "sanity_elixir", "generated"),
    (4006, "echo_shard", "void_whispers_tome", "generated"),
]

EXTRA_VARIANT_MODELS: list[tuple[str, str]] = [
    ("stormcaller_bow_pulling_0", "generated"),
    ("stormcaller_bow_pulling_1", "generated"),
    ("stormcaller_bow_pulling_2", "generated"),
    ("nuke_rod_cast", "handheld"),
    ("stab_rod_cast", "handheld"),
    ("dogs_rod_cast", "handheld"),
    ("stasis_rod_cast", "handheld"),
]


def _ctx_split(model_id: str) -> dict:
    return {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [
            {
                "when": ["gui"],
                "model": {
                    "type": "minecraft:model",
                    "model": f"cybercraft:item/{model_id}",
                },
            }
        ],
        "fallback": {
            "type": "minecraft:model",
            "model": f"cybercraft:item/{model_id}_3d",
        },
    }


def custom_item_model(base_item: str, model_id: str) -> dict:
    if base_item == "bow" and model_id == "stormcaller_bow":
        return {
            "type": "minecraft:condition",
            "property": "minecraft:using_item",
            "on_false": _ctx_split("stormcaller_bow"),
            "on_true": {
                "type": "minecraft:range_dispatch",
                "property": "minecraft:use_duration",
                "scale": 0.05,
                "fallback": _ctx_split("stormcaller_bow_pulling_0"),
                "entries": [
                    {"threshold": 0.65, "model": _ctx_split("stormcaller_bow_pulling_1")},
                    {"threshold": 0.90, "model": _ctx_split("stormcaller_bow_pulling_2")},
                ],
            },
        }
    if base_item == "fishing_rod" and f"{model_id}_cast" in rp_art.ITEM_DRAWERS:
        return {
            "type": "minecraft:condition",
            "property": "minecraft:fishing_rod/cast",
            "on_false": _ctx_split(model_id),
            "on_true": _ctx_split(f"{model_id}_cast"),
        }
    return _ctx_split(model_id)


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


def validate_3d_model(model_id: str, data: dict, available_textures: set[str]) -> None:
    textures = data.get("textures", {})
    for key, val in textures.items():
        tex_name = val.split(":item/")[-1]
        assert tex_name in available_textures, f"{model_id}_3d missing texture {val}"

    elements = data.get("elements", [])
    assert elements, f"{model_id}_3d has no elements"
    for idx, el in enumerate(elements):
        for axis in range(3):
            f_val = el["from"][axis]
            t_val = el["to"][axis]
            assert -16.0 <= f_val <= 32.0, f"{model_id}_3d elem {idx} from={f_val} out of [-16,32]"
            assert -16.0 <= t_val <= 32.0, f"{model_id}_3d elem {idx} to={t_val} out of [-16,32]"
            assert f_val <= t_val, f"{model_id}_3d elem {idx} inverted bounds"
        if "rotation" in el:
            ang = el["rotation"]["angle"]
            assert ang in rp_models3d.ALLOWED_ANGLES, f"{model_id}_3d elem {idx} bad angle {ang}"
        for face_name, face in el["faces"].items():
            uv = face["uv"]
            assert all(0.0 <= u <= 16.0 for u in uv), f"{model_id}_3d elem {idx} {face_name} uv={uv}"
            tref = face["texture"].lstrip("#")
            assert tref in textures, f"{model_id}_3d elem {idx} {face_name} bad tref {tref}"


def main() -> int:
    # Clean generated subdirectories cleanly while preserving bespoke pack.png
    for sub in ("assets",):
        sub_dir = SRC_DIR / sub
        if sub_dir.exists():
            for p in sorted(sub_dir.rglob("*"), reverse=True):
                if p.is_file():
                    p.unlink()
    SRC_DIR.mkdir(parents=True, exist_ok=True)
    OUT_DIR.mkdir(parents=True, exist_ok=True)

    # 1. pack.mcmeta & bespoke 128x128 pack.png
    mcmeta = {
        "pack": {
            "description": "\u00a7b\u00a7lCYBER\u00a7d\u00a7lCRAFT \u00a7732x Animated & 3D Custom Items",
            "pack_format": 75,
            "supported_formats": [46, 75],
            "min_format": [46, 0],
            "max_format": [75, 0],
        }
    }
    (SRC_DIR / "pack.mcmeta").write_text(json.dumps(mcmeta, indent=2) + "\n", encoding="utf-8")
    if PACK_ICON_ASSET.exists():
        (SRC_DIR / "pack.png").write_bytes(PACK_ICON_ASSET.read_bytes())
    assert (SRC_DIR / "pack.png").exists(), "Missing resource-pack-src/pack.png and tools/assets/pack.png!"

    tex_dir = SRC_DIR / "assets" / "cybercraft" / "textures" / "item"
    mod_dir = SRC_DIR / "assets" / "cybercraft" / "models" / "item"
    items_dir = SRC_DIR / "assets" / "minecraft" / "items"
    legacy_mod_dir = SRC_DIR / "assets" / "minecraft" / "models" / "item"
    for d in (tex_dir, mod_dir, items_dir, legacy_mod_dir):
        d.mkdir(parents=True, exist_ok=True)

    # 2. Render 12 animated 32x32 3D material textures (`mat_*.png` + `.mcmeta`)
    available_textures: set[str] = set()
    for mat_id in sorted(rp_art.MATERIAL_DEFS):
        png_bytes, anim_meta = rp_art.build_material_png(mat_id)
        (tex_dir / f"{mat_id}.png").write_bytes(png_bytes)
        (tex_dir / f"{mat_id}.png.mcmeta").write_text(json.dumps(anim_meta, indent=2) + "\n", encoding="utf-8")
        available_textures.add(mat_id)

    # 3. Render animated 32x32 sprites + 2D GUI models + true 3D `_3d` models
    by_base: dict[str, list[tuple[int, str, str]]] = {}
    all_render_specs: list[tuple[str, str]] = [(m, gp) for _, _, m, gp in CUSTOM_ITEMS] + EXTRA_VARIANT_MODELS
    for model_id, gui_parent in all_render_specs:
        png_bytes, anim_meta = rp_art.build_item_png(model_id)
        (tex_dir / f"{model_id}.png").write_bytes(png_bytes)
        (tex_dir / f"{model_id}.png.mcmeta").write_text(json.dumps(anim_meta, indent=2) + "\n", encoding="utf-8")
        available_textures.add(model_id)

        # Crisp 2D animated GUI model
        gui_model = {
            "parent": f"minecraft:item/{gui_parent}",
            "textures": {"layer0": f"cybercraft:item/{model_id}"},
        }
        (mod_dir / f"{model_id}.json").write_text(json.dumps(gui_model, indent=2) + "\n", encoding="utf-8")

        # Full glowing 3D multi-element handheld/world model
        model_3d = rp_models3d.build_3d_model(model_id)
        validate_3d_model(model_id, model_3d, available_textures)
        (mod_dir / f"{model_id}_3d.json").write_text(json.dumps(model_3d, indent=2) + "\n", encoding="utf-8")

    for cmd, base_item, model_id, gui_parent in CUSTOM_ITEMS:
        by_base.setdefault(base_item, []).append((cmd, model_id, gui_parent))

    # 4. Emit 1.21.4+ `assets/minecraft/items/<base>.json` with `display_context` 2D-GUI / 3D-World split
    for base_item, variants in sorted(by_base.items()):
        variants_sorted = sorted(variants, key=lambda v: v[0])
        entries = []
        overrides = []
        for idx, (cmd, model_id, _) in enumerate(variants_sorted):
            entries.append({
                "threshold": cmd,
                "model": custom_item_model(base_item, model_id),
            })
            overrides.append({
                "predicate": {"custom_model_data": cmd},
                "model": f"cybercraft:item/{model_id}_3d",
            })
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

    # 5. Deterministic zip build + SHA1
    file_count = 0
    with zipfile.ZipFile(OUT_ZIP, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        for path in sorted(SRC_DIR.rglob("*")):
            if path.is_file():
                rel = path.relative_to(SRC_DIR).as_posix()
                zi = zipfile.ZipInfo(rel, date_time=(2026, 12, 1, 0, 0, 0))
                zi.compress_type = zipfile.ZIP_DEFLATED
                zi.external_attr = 0o644 << 16
                zf.writestr(zi, path.read_bytes())
                file_count += 1

    sha1 = hashlib.sha1(OUT_ZIP.read_bytes()).hexdigest()
    OUT_SHA1.write_text(sha1 + "\n", encoding="utf-8")

    readme = (
        "CyberCraft Custom Resource Pack (Minecraft 1.21.4 - 1.21.11)\n"
        "=============================================================\n"
        f"File: cybercraft-pack.zip\nSHA1: {sha1}\n"
        f"Custom models: {len(CUSTOM_ITEMS)} 32x32 animated GUI icons + {len(CUSTOM_ITEMS)} full 3D models ({file_count} zip entries)\n\n"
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
        txt = props_path.read_text(encoding="utf-8")
        if "resource-pack-sha1=" in txt:
            txt = re.sub(r"(?m)^resource-pack-sha1=.*$", f"resource-pack-sha1={sha1}", txt)
            props_path.write_text(txt, encoding="utf-8")

    print(
        f"Built {OUT_ZIP} ({OUT_ZIP.stat().st_size} bytes, {len(CUSTOM_ITEMS)} custom items, "
        f"{file_count} zip files, sha1={sha1})"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
