"""
True 3D Multi-Element Blockbench-Style Item Model Generator
for the CyberCraft Resource Pack (Minecraft 1.21.4 - 1.21.11).

Generates sculpted 3D models (`<id>_3d.json`) strictly compliant with
Minecraft's BlockElement limits:
  - coordinates within [-16, 32]
  - rotations ONLY in {-45, -22.5, 0, 22.5, 45}
  - UVs within [0, 16]
"""

from __future__ import annotations

ALLOWED_ANGLES = (-45.0, -22.5, 0.0, 22.5, 45.0)


def _clamp(v: float, lo: float, hi: float) -> float:
    return max(lo, min(hi, round(v, 3)))


def _box(
    x0: float, y0: float, z0: float,
    x1: float, y1: float, z1: float,
    tex: str = "#metal",
    glow: bool = False,
    rot: tuple[float, str, list[float]] | None = None,
) -> dict:
    fx0, fy0, fz0 = _clamp(min(x0, x1), -16.0, 32.0), _clamp(min(y0, y1), -16.0, 32.0), _clamp(min(z0, z1), -16.0, 32.0)
    fx1, fy1, fz1 = _clamp(max(x0, x1), -16.0, 32.0), _clamp(max(y0, y1), -16.0, 32.0), _clamp(max(z0, z1), -16.0, 32.0)
    # Derive neat [0, 16] UVs based on relative box dimensions
    dx = max(0.5, min(16.0, fx1 - fx0))
    dy = max(0.5, min(16.0, fy1 - fy0))
    dz = max(0.5, min(16.0, fz1 - fz0))
    tref = tex if tex.startswith("#") else f"#{tex}"
    elem: dict = {
        "from": [fx0, fy0, fz0],
        "to": [fx1, fy1, fz1],
        "faces": {
            "north": {"uv": [0, 0, round(dx, 2), round(dy, 2)], "texture": tref},
            "south": {"uv": [0, 0, round(dx, 2), round(dy, 2)], "texture": tref},
            "east":  {"uv": [0, 0, round(dz, 2), round(dy, 2)], "texture": tref},
            "west":  {"uv": [0, 0, round(dz, 2), round(dy, 2)], "texture": tref},
            "up":    {"uv": [0, 0, round(dx, 2), round(dz, 2)], "texture": tref},
            "down":  {"uv": [0, 0, round(dx, 2), round(dz, 2)], "texture": tref},
        },
    }
    if glow:
        elem["shade"] = False
        elem["light_emission"] = 15
    if rot is not None:
        ang, axis, origin = rot
        assert ang in ALLOWED_ANGLES, f"Invalid rotation angle {ang}"
        assert axis in ("x", "y", "z"), f"Invalid rotation axis {axis}"
        elem["rotation"] = {
            "angle": ang,
            "axis": axis,
            "origin": [round(origin[0], 3), round(origin[1], 3), round(origin[2], 3)],
        }
    return elem


def _display_weapon() -> dict:
    return {
        "thirdperson_righthand": {"rotation": [0, -90, 20], "translation": [0, 4.5, 1.5], "scale": [0.95, 0.95, 0.95]},
        "thirdperson_lefthand":  {"rotation": [0, 90, -20], "translation": [0, 4.5, 1.5], "scale": [0.95, 0.95, 0.95]},
        "firstperson_righthand": {"rotation": [0, -90, 22], "translation": [1.5, 3.4, 1.2], "scale": [0.8, 0.8, 0.8]},
        "firstperson_lefthand":  {"rotation": [0, 90, -22], "translation": [1.5, 3.4, 1.2], "scale": [0.8, 0.8, 0.8]},
        "ground": {"rotation": [0, 0, 45], "translation": [0, 3.5, 0], "scale": [0.65, 0.65, 0.65]},
        "fixed":  {"rotation": [0, 0, 45], "translation": [0, -1.0, 0], "scale": [0.78, 0.78, 0.78]},
        "gui":    {"rotation": [25, 45, 0], "translation": [0, -1.0, 0], "scale": [0.68, 0.68, 0.68]},
    }


def _display_gauntlet() -> dict:
    return {
        "thirdperson_righthand": {"rotation": [65, 0, 0], "translation": [0, 2.5, 1.8], "scale": [0.92, 0.92, 0.92]},
        "thirdperson_lefthand":  {"rotation": [65, 0, 0], "translation": [0, 2.5, 1.8], "scale": [0.92, 0.92, 0.92]},
        "firstperson_righthand": {"rotation": [14, -22, -6], "translation": [1.2, 2.5, 0.8], "scale": [0.95, 0.95, 0.95]},
        "firstperson_lefthand":  {"rotation": [14, 22, 6], "translation": [1.2, 2.5, 0.8], "scale": [0.95, 0.95, 0.95]},
        "ground": {"rotation": [20, 0, 0], "translation": [0, 3.0, 0], "scale": [0.75, 0.75, 0.75]},
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
        "gui":    {"rotation": [25, 35, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
    }


def _display_relic() -> dict:
    return {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3.0, 1.2], "scale": [0.72, 0.72, 0.72]},
        "thirdperson_lefthand":  {"rotation": [0, 0, 0], "translation": [0, 3.0, 1.2], "scale": [0.72, 0.72, 0.72]},
        "firstperson_righthand": {"rotation": [0, -25, 0], "translation": [1.5, 3.0, 0.8], "scale": [0.72, 0.72, 0.72]},
        "firstperson_lefthand":  {"rotation": [0, 25, 0], "translation": [1.5, 3.0, 0.8], "scale": [0.72, 0.72, 0.72]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0], "scale": [0.75, 0.75, 0.75]},
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
        "gui":    {"rotation": [25, 45, 0], "translation": [0, 0, 0], "scale": [0.82, 0.82, 0.82]},
    }


def _wrap(textures: dict[str, str], elements: list[dict], display: dict) -> dict:
    if "particle" not in textures:
        first = next(iter(textures.values()))
        textures = {"particle": first, **textures}
    return {
        "gui_light": "front",
        "textures": textures,
        "elements": elements,
        "display": display,
    }


# ---------------------------------------------------------------------------
# 1. Hand of God 3D Cosmic Infinity Gauntlets (9 distinct 3D sculptures)
# ---------------------------------------------------------------------------
GAUNTLET_MATS: dict[str, tuple[str, str, str]] = {
    "hog_celestial": ("mat_gold", "mat_air", "mat_fire"),
    "hog_time": ("mat_gold", "mat_obsidian", "mat_water"),
    "hog_reality": ("mat_crimson", "mat_obsidian", "mat_void"),
    "hog_matter": ("mat_gold", "mat_obsidian", "mat_nature"),
    "hog_telekinesis": ("mat_crimson", "mat_gold", "mat_crimson"),
    "hog_speed": ("mat_lightning", "mat_gold", "mat_air"),
    "hog_heat_vision": ("mat_obsidian", "mat_gold", "mat_fire"),
    "hog_void": ("mat_obsidian", "mat_void", "mat_void"),
    "hog_electro": ("mat_obsidian", "mat_gold", "mat_lightning"),
}


def build_gauntlet_3d(model_id: str) -> dict:
    metal, accent, glow = GAUNTLET_MATS[model_id]
    tex = {
        "metal": f"cybercraft:item/{metal}",
        "accent": f"cybercraft:item/{accent}",
        "glow": f"cybercraft:item/{glow}",
    }
    e: list[dict] = [
        # Forearm cuff + double glowing power bands
        _box(4.4, 0, 4.9, 11.6, 6.6, 11.1, "#metal"),
        _box(4.1, 5.7, 4.6, 11.9, 7.3, 11.4, "#accent"),
        _box(4.1, 0.8, 4.6, 11.9, 2.2, 11.4, "#accent"),
        _box(4.2, 3.1, 4.7, 11.8, 4.0, 11.3, "#glow", glow=True),
        # Central armored palm & backhand chassis
        _box(3.9, 7.3, 4.9, 12.1, 13.6, 11.1, "#metal"),
        # Sculpted backhand & palm Energy Sockets (visible from BOTH 1st & 3rd person!)
        _box(4.7, 8.0, 4.2, 11.3, 12.8, 11.8, "#accent"),
        _box(6.2, 8.7, 3.7, 9.8, 12.1, 12.3, "#glow", glow=True),
        # 4 articulated armored fingers + gold/accent tips
        _box(4.0, 13.6, 5.2, 5.8, 18.2, 7.8, "#metal"),
        _box(6.0, 13.6, 5.1, 7.8, 19.2, 7.9, "#metal"),
        _box(8.0, 13.6, 5.1, 9.8, 18.7, 7.9, "#metal"),
        _box(10.0, 13.6, 5.3, 11.9, 17.4, 7.8, "#metal"),
        _box(4.0, 16.8, 5.1, 5.8, 18.2, 7.9, "#accent"),
        _box(6.0, 17.8, 5.0, 7.8, 19.2, 8.0, "#accent"),
        _box(8.0, 17.3, 5.0, 9.8, 18.7, 8.0, "#accent"),
        _box(10.0, 16.0, 5.2, 11.9, 17.4, 7.9, "#accent"),
        # 4 Glowing Knuckle Infinity Gems spanning both sides
        _box(4.3, 12.7, 4.0, 5.5, 13.9, 12.0, "#glow", glow=True),
        _box(6.3, 12.7, 4.0, 7.5, 13.9, 12.0, "#glow", glow=True),
        _box(8.3, 12.7, 4.0, 9.5, 13.9, 12.0, "#glow", glow=True),
        _box(10.3, 12.7, 4.0, 11.5, 13.9, 12.0, "#glow", glow=True),
        # Articulated Thumb + Thumb Gem
        _box(11.8, 8.8, 5.6, 14.6, 13.3, 8.6, "#metal", rot=(-22.5, "z", [12, 9, 7])),
        _box(12.2, 10.2, 5.0, 13.4, 11.6, 9.2, "#glow", glow=True),
    ]

    # Power-specific 3D hovering crest!
    if model_id == "hog_celestial":
        e.extend([
            _box(5.5, 20.5, 5.5, 10.5, 25.5, 10.5, "#glow", glow=True, rot=(45, "y", [8, 23, 8])),
            _box(2.0, 22.4, 6.8, 14.0, 23.6, 9.2, "#accent", glow=True, rot=(22.5, "z", [8, 23, 8])),
        ])
    elif model_id == "hog_time":
        e.extend([
            _box(3.5, 19.8, 7.3, 12.5, 21.0, 8.7, "#metal", glow=True, rot=(22.5, "x", [8, 22, 8])),
            _box(3.5, 23.0, 7.3, 12.5, 24.2, 8.7, "#metal", glow=True, rot=(-22.5, "x", [8, 22, 8])),
            _box(7.0, 19.8, 7.0, 9.0, 24.2, 9.0, "#glow", glow=True),
        ])
    elif model_id == "hog_reality":
        e.extend([
            _box(2.5, 18.0, 6.5, 4.5, 22.0, 8.5, "#glow", glow=True, rot=(22.5, "z", [3.5, 20, 7.5])),
            _box(11.5, 19.0, 6.5, 13.5, 23.0, 8.5, "#accent", glow=True, rot=(-22.5, "z", [12.5, 21, 7.5])),
            _box(6.5, 21.0, 6.5, 9.5, 25.5, 9.5, "#glow", glow=True, rot=(45, "y", [8, 23, 8])),
        ])
    elif model_id == "hog_matter":
        e.extend([
            _box(5.8, 20.5, 6.2, 10.2, 24.8, 9.8, "#glow", glow=True, rot=(45, "z", [8, 22.5, 8])),
            _box(2.0, 19.0, 6.5, 3.6, 20.6, 8.1, "#accent", glow=True),
            _box(12.4, 18.5, 7.5, 14.0, 20.1, 9.1, "#metal", glow=True),
        ])
    elif model_id == "hog_telekinesis":
        e.extend([
            _box(2.5, 21.0, 7.2, 13.5, 22.2, 8.8, "#glow", glow=True, rot=(22.5, "z", [8, 21.6, 8])),
            _box(2.5, 21.0, 7.2, 13.5, 22.2, 8.8, "#glow", glow=True, rot=(-22.5, "z", [8, 21.6, 8])),
        ])
    elif model_id == "hog_speed":
        e.extend([
            _box(0.5, 8.0, 7.2, 4.2, 16.5, 8.8, "#glow", glow=True, rot=(22.5, "z", [4, 10, 8])),
            _box(11.8, 8.0, 7.2, 15.5, 16.5, 8.8, "#glow", glow=True, rot=(-22.5, "z", [12, 10, 8])),
        ])
    elif model_id == "hog_heat_vision":
        e.extend([
            _box(6.6, 15.0, 2.0, 7.4, 24.5, 3.2, "#glow", glow=True, rot=(-22.5, "x", [7, 15, 3])),
            _box(8.6, 15.0, 2.0, 9.4, 24.5, 3.2, "#glow", glow=True, rot=(-22.5, "x", [9, 15, 3])),
        ])
    elif model_id == "hog_void":
        e.extend([
            _box(5.8, 20.5, 5.8, 10.2, 24.9, 10.2, "#metal"),
            _box(2.5, 22.2, 6.8, 13.5, 23.2, 9.2, "#glow", glow=True, rot=(22.5, "z", [8, 22.7, 8])),
            _box(2.5, 22.2, 6.8, 13.5, 23.2, 9.2, "#accent", glow=True, rot=(-22.5, "z", [8, 22.7, 8])),
        ])
    elif model_id == "hog_electro":
        e.extend([
            _box(4.5, 19.2, 7.0, 5.7, 25.2, 8.2, "#glow", glow=True, rot=(22.5, "z", [5, 19, 7.5])),
            _box(10.3, 19.2, 7.0, 11.5, 25.2, 8.2, "#glow", glow=True, rot=(-22.5, "z", [11, 19, 7.5])),
            _box(7.3, 19.8, 7.2, 8.7, 26.5, 8.6, "#accent", glow=True),
        ])

    return _wrap(tex, e, _display_gauntlet())


# ---------------------------------------------------------------------------
# 2. Elemental SMP 5 Mythic 3D Weapons
# ---------------------------------------------------------------------------
def build_weapon_3d(model_id: str) -> dict:
    if model_id == "inferno_edge":
        tex = {"metal": "cybercraft:item/mat_obsidian", "gold": "cybercraft:item/mat_gold", "glow": "cybercraft:item/mat_fire"}
        e = [
            _box(6.8, -5.0, 6.8, 9.2, -2.5, 9.2, "#gold"),
            _box(7.2, -4.5, 7.2, 8.8, -3.0, 8.8, "#glow", glow=True),
            _box(7.2, -2.5, 7.2, 8.8, 5.0, 8.8, "#metal"),
            # Horned Golden Dragon Crossguard
            _box(3.0, 5.0, 6.6, 13.0, 7.2, 9.4, "#gold"),
            _box(1.2, 6.5, 7.0, 3.8, 10.5, 9.0, "#gold", rot=(22.5, "z", [3, 7, 8])),
            _box(12.2, 6.5, 7.0, 14.8, 10.5, 9.0, "#gold", rot=(-22.5, "z", [13, 7, 8])),
            _box(6.8, 5.2, 6.2, 9.2, 7.4, 9.8, "#glow", glow=True),
            # Giant Beveled Obsidian & Magma Blade
            _box(5.8, 7.2, 7.3, 10.2, 26.5, 8.7, "#metal"),
            _box(6.4, 26.5, 7.4, 9.6, 29.5, 8.6, "#metal"),
            _box(7.1, 29.5, 7.5, 8.9, 31.5, 8.5, "#glow", glow=True),
            # Pulsing Molten Core Fuller
            _box(7.1, 7.5, 6.9, 8.9, 28.5, 9.1, "#glow", glow=True),
        ]
        return _wrap(tex, e, _display_weapon())

    if model_id == "tidal_trident":
        tex = {"metal": "cybercraft:item/mat_water", "gold": "cybercraft:item/mat_gold", "glow": "cybercraft:item/mat_ice"}
        e = [
            _box(6.8, -6.0, 6.8, 9.2, -4.0, 9.2, "#glow", glow=True),
            _box(7.3, -4.0, 7.3, 8.7, 14.5, 8.7, "#metal"),
            _box(6.8, 4.0, 6.8, 9.2, 5.5, 9.2, "#gold"),
            # Ornate Gold Crown
            _box(3.5, 14.5, 6.8, 12.5, 16.5, 9.2, "#gold"),
            _box(6.6, 14.0, 6.3, 9.4, 17.0, 9.7, "#glow", glow=True),
            # Long Center Crystal Spearhead
            _box(7.0, 16.5, 7.0, 9.0, 29.0, 9.0, "#glow", glow=True),
            _box(7.4, 29.0, 7.4, 8.6, 31.8, 8.6, "#glow", glow=True),
            # Left & Right Curved Ocean Tines
            _box(3.4, 16.0, 7.2, 5.0, 25.0, 8.8, "#metal", rot=(22.5, "z", [4.2, 16, 8])),
            _box(11.0, 16.0, 7.2, 12.6, 25.0, 8.8, "#metal", rot=(-22.5, "z", [11.8, 16, 8])),
            _box(2.0, 24.0, 7.3, 3.2, 27.5, 8.7, "#gold"),
            _box(12.8, 24.0, 7.3, 14.0, 27.5, 8.7, "#gold"),
        ]
        return _wrap(tex, e, _display_weapon())

    if model_id == "tectonic_hammer":
        tex = {"metal": "cybercraft:item/mat_earth", "gold": "cybercraft:item/mat_gold", "glow": "cybercraft:item/mat_nature"}
        e = [
            _box(6.7, -5.0, 6.7, 9.3, -3.0, 9.3, "#gold"),
            _box(7.2, -3.0, 7.2, 8.8, 16.5, 8.8, "#metal"),
            _box(6.8, 13.5, 6.8, 9.2, 16.0, 9.2, "#gold"),
            # Colossal Twin-Anvil Basalt Hammerhead
            _box(1.5, 16.5, 3.8, 14.5, 25.0, 12.2, "#metal"),
            # Gold End Plates & Brackets
            _box(0.8, 17.0, 4.2, 2.0, 24.5, 11.8, "#gold"),
            _box(14.0, 17.0, 4.2, 15.2, 24.5, 11.8, "#gold"),
            # Glowing Emerald Tectonic Fissures + Top Spire
            _box(2.0, 20.0, 3.5, 14.0, 21.5, 12.5, "#glow", glow=True),
            _box(6.8, 25.0, 6.8, 9.2, 29.0, 9.2, "#glow", glow=True, rot=(45, "y", [8, 27, 8])),
        ]
        return _wrap(tex, e, _display_weapon())

    if model_id.startswith("stormcaller_bow"):
        pull = 2 if model_id.endswith("_2") else (1 if model_id.endswith("_1") else (0 if model_id.endswith("_0") else -1))
        tex = {"metal": "cybercraft:item/mat_lightning", "gold": "cybercraft:item/mat_gold", "glow": "cybercraft:item/mat_ice"}
        str_z = 14.5 + max(0, pull + 1) * 1.4
        arr_z = max(0.5, 0.5 + max(0, pull + 1) * 1.2)
        e = [
            # Crystal Grip
            _box(6.8, 5.0, 6.8, 9.2, 11.0, 9.2, "#glow", glow=True),
            # Sculpted Recurve Limbs
            _box(7.0, 11.0, 7.0, 9.0, 18.0, 9.0, "#gold", rot=(22.5, "x", [8, 11, 8])),
            _box(7.1, 17.0, 10.2, 8.9, 23.0, 11.8, "#metal", rot=(45, "x", [8, 17, 11])),
            _box(7.0, -2.0, 7.0, 9.0, 5.0, 9.0, "#gold", rot=(-22.5, "x", [8, 5, 8])),
            _box(7.1, -7.0, 10.2, 8.9, -1.0, 11.8, "#metal", rot=(-45, "x", [8, -1, 11])),
            # Glowing Electric Bowstring (pulled back during draw states)
            _box(7.7, 8.0, str_z, 8.3, 20.5, str_z + 0.6, "#glow", glow=True,
                 rot=(-22.5, "x", [8, 8, str_z]) if pull >= 1 else None),
            _box(7.7, -4.5, str_z, 8.3, 8.0, str_z + 0.6, "#glow", glow=True,
                 rot=(22.5, "x", [8, 8, str_z]) if pull >= 1 else None),
            # Nocked Thunder Arrow
            _box(7.6, 7.5, arr_z, 8.4, 8.5, str_z, "#gold", glow=True),
            _box(6.8 if pull == 2 else 7.0, 6.8 if pull == 2 else 7.0, arr_z - 3.0,
                 9.2 if pull == 2 else 9.0, 9.2 if pull == 2 else 9.0, arr_z + 0.6, "#glow", glow=True),
        ]
        return _wrap(tex, e, _display_weapon())

    # abyssal_scythe
    tex = {"metal": "cybercraft:item/mat_obsidian", "gold": "cybercraft:item/mat_gold", "glow": "cybercraft:item/mat_void"}
    e = [
        _box(6.7, -6.0, 6.7, 9.3, -3.5, 9.3, "#glow", glow=True),
        _box(7.2, -3.5, 7.2, 8.8, 22.5, 8.8, "#metal"),
        _box(6.8, 5.0, 6.8, 9.2, 6.8, 9.2, "#gold"),
        _box(6.6, 19.8, 6.6, 9.4, 23.0, 9.4, "#gold"),
        # Abyssal Void Eye at Scythe Joint
        _box(6.1, 21.2, 6.1, 9.9, 24.8, 9.9, "#glow", glow=True),
        # Sweeping 3-Segment Crescent Reaper Blade curving smoothly outward & down (+Z -> -Y)
        # Segment 1 (horizontal bridge)
        _box(7.2, 22.0, 8.5, 8.8, 25.4, 17.5, "#metal"),
        _box(7.3, 25.2, 8.5, 8.7, 26.2, 17.8, "#glow", glow=True),
        # Segment 2 (+22.5 deg X rotation curves +Z downward cleanly!)
        _box(7.3, 22.2, 17.0, 8.7, 25.0, 24.5, "#metal", rot=(22.5, "x", [8, 23.8, 17.2])),
        _box(7.4, 24.8, 17.0, 8.6, 25.8, 24.8, "#glow", glow=True, rot=(22.5, "x", [8, 23.8, 17.2])),
        # Segment 3 (sharp curved tip at +45 deg)
        _box(7.5, 19.6, 23.5, 8.5, 21.6, 29.0, "#glow", glow=True, rot=(45.0, "x", [8, 20.8, 23.5])),
        # Back spike counter-blade
        _box(7.3, 22.5, 4.0, 8.7, 24.8, 6.5, "#gold"),
    ]
    return _wrap(tex, e, _display_weapon())


# ---------------------------------------------------------------------------
# 3. Elemental Relics, Cores & Unstable Orbital Rods (3D Floating Sculptures)
# ---------------------------------------------------------------------------
RELIC_MATS: dict[str, tuple[str, str, str]] = {
    "fire_relic": ("mat_gold", "mat_fire", "mat_fire"),
    "water_relic": ("mat_water", "mat_gold", "mat_ice"),
    "earth_relic": ("mat_obsidian", "mat_earth", "mat_nature"),
    "air_relic": ("mat_air", "mat_gold", "mat_ice"),
    "lightning_relic": ("mat_gold", "mat_lightning", "mat_lightning"),
    "ice_relic": ("mat_ice", "mat_water", "mat_ice"),
    "nature_relic": ("mat_nature", "mat_earth", "mat_crimson"),
    "shadow_relic": ("mat_obsidian", "mat_void", "mat_void"),
    "elemental_core": ("mat_gold", "mat_fire", "mat_lightning"),
    "nature_core": ("mat_earth", "mat_nature", "mat_nature"),
    "shadow_core": ("mat_obsidian", "mat_void", "mat_ice"),
    "reroll_scroll": ("mat_gold", "mat_air", "mat_lightning"),
    "mana_crystal": ("mat_water", "mat_ice", "mat_ice"),
    "elemental_talisman": ("mat_gold", "mat_fire", "mat_lightning"),
    "storm_core": ("mat_gold", "mat_lightning", "mat_lightning"),
    "frost_core": ("mat_water", "mat_ice", "mat_ice"),
}


def build_relic_3d(model_id: str) -> dict:
    m, a, g = RELIC_MATS[model_id]
    tex = {"metal": f"cybercraft:item/{m}", "accent": f"cybercraft:item/{a}", "glow": f"cybercraft:item/{g}"}
    e = [
        # Octahedral Glowing Core + Tilted Gyro Rings
        _box(5.0, 5.0, 5.0, 11.0, 11.0, 11.0, "#glow", glow=True, rot=(45, "y", [8, 8, 8])),
        _box(4.8, 4.8, 4.8, 11.2, 11.2, 11.2, "#accent", glow=True, rot=(45, "z", [8, 8, 8])),
        _box(2.2, 7.2, 7.2, 13.8, 8.8, 8.8, "#metal", rot=(22.5, "z", [8, 8, 8])),
        _box(2.2, 7.2, 7.2, 13.8, 8.8, 8.8, "#metal", rot=(-22.5, "z", [8, 8, 8])),
        _box(7.2, 2.2, 7.2, 8.8, 13.8, 8.8, "#accent", glow=True, rot=(22.5, "x", [8, 8, 8])),
    ]
    if model_id == "shadow_relic":
        e.extend([
            _box(2.5, 11.0, 6.8, 4.5, 16.0, 9.2, "#metal", rot=(22.5, "z", [3.5, 11, 8])),
            _box(11.5, 11.0, 6.8, 13.5, 16.0, 9.2, "#metal", rot=(-22.5, "z", [12.5, 11, 8])),
        ])
    elif model_id == "fire_relic":
        e.extend([
            _box(6.5, 11.0, 6.5, 9.5, 16.5, 9.5, "#glow", glow=True),
            _box(3.5, 9.5, 7.0, 5.5, 14.5, 9.0, "#accent", glow=True, rot=(22.5, "z", [4.5, 9.5, 8])),
            _box(10.5, 9.5, 7.0, 12.5, 14.5, 9.0, "#accent", glow=True, rot=(-22.5, "z", [11.5, 9.5, 8])),
        ])
    elif model_id in ("air_relic", "lightning_relic"):
        e.extend([
            _box(0.5, 7.5, 7.2, 5.0, 13.5, 8.8, "#glow", glow=True, rot=(22.5, "z", [5, 8, 8])),
            _box(11.0, 7.5, 7.2, 15.5, 13.5, 8.8, "#glow", glow=True, rot=(-22.5, "z", [11, 8, 8])),
        ])
    return _wrap(tex, e, _display_relic())


def build_orbital_3d(model_id: str) -> dict:
    if model_id == "protagonist_token":
        tex = {"metal": "cybercraft:item/mat_gold", "accent": "cybercraft:item/mat_crimson", "glow": "cybercraft:item/mat_fire"}
        e = [
            _box(5.5, 5.5, 6.0, 10.5, 10.5, 10.0, "#glow", glow=True, rot=(45, "z", [8, 8, 8])),
            _box(0.2, 7.5, 7.0, 5.5, 14.5, 9.0, "#metal", rot=(22.5, "z", [5.5, 8, 8])),
            _box(10.5, 7.5, 7.0, 15.8, 14.5, 9.0, "#metal", rot=(-22.5, "z", [10.5, 8, 8])),
            _box(3.5, 7.0, 7.2, 12.5, 8.8, 8.8, "#accent", glow=True, rot=(22.5, "x", [8, 8, 8])),
        ]
        return _wrap(tex, e, _display_relic())

    if model_id == "orbital_stick_cannon":
        tex = {"metal": "cybercraft:item/mat_nuke", "accent": "cybercraft:item/mat_gold", "glow": "cybercraft:item/mat_fire"}
        e = [
            _box(7.1, -3.5, 7.1, 8.9, 19.5, 8.9, "#metal"),
            _box(6.4, 8.0, 6.4, 9.6, 10.5, 9.6, "#accent"),
            _box(6.4, 15.0, 6.4, 9.6, 17.5, 9.6, "#accent"),
            _box(5.0, 19.5, 5.0, 11.0, 25.5, 11.0, "#glow", glow=True, rot=(45, "y", [8, 22.5, 8])),
            _box(3.8, 19.0, 7.2, 5.4, 26.5, 8.8, "#accent", rot=(22.5, "z", [4.8, 19.5, 8])),
            _box(10.6, 19.0, 7.2, 12.2, 26.5, 8.8, "#accent", rot=(-22.5, "z", [11.2, 19.5, 8])),
            _box(6.9, 25.5, 6.9, 9.1, 30.8, 9.1, "#glow", glow=True),
        ]
        return _wrap(tex, e, _display_weapon())

    if model_id == "chunk_rod":
        tex = {"metal": "cybercraft:item/mat_obsidian", "accent": "cybercraft:item/mat_nuke", "glow": "cybercraft:item/mat_void"}
        e = [
            _box(4.5, 4.5, 4.5, 11.5, 11.5, 11.5, "#glow", glow=True, rot=(45, "y", [8, 8, 8])),
            _box(2.0, 2.0, 2.0, 4.0, 14.0, 4.0, "#metal"),
            _box(12.0, 2.0, 2.0, 14.0, 14.0, 4.0, "#metal"),
            _box(2.0, 2.0, 12.0, 4.0, 14.0, 14.0, "#metal"),
            _box(12.0, 2.0, 12.0, 14.0, 14.0, 14.0, "#metal"),
            _box(2.0, 13.0, 2.0, 14.0, 14.5, 14.0, "#accent"),
        ]
        return _wrap(tex, e, _display_relic())

    cast = model_id.endswith("_cast")
    base_id = model_id[:-5] if cast else model_id
    mats = {
        "nuke_rod": ("mat_nuke", "mat_gold", "mat_fire"),
        "stab_rod": ("mat_obsidian", "mat_gold", "mat_lightning"),
        "dogs_rod": ("mat_water", "mat_air", "mat_ice"),
        "stasis_rod": ("mat_obsidian", "mat_lightning", "mat_void"),
    }
    m, a, g = mats[base_id]
    tex = {"metal": f"cybercraft:item/{m}", "accent": f"cybercraft:item/{a}", "glow": f"cybercraft:item/{g}"}
    e = [
        _box(7.2, -3.0, 7.2, 8.8, 19.0, 8.8, "#metal"),
        _box(6.5, 12.5, 6.5, 9.5, 15.0, 9.5, "#accent"),
        _box(5.6, 19.0, 5.6, 10.4, 24.5, 10.4, "#glow", glow=True, rot=(45, "y", [8, 21.5, 8])),
        _box(4.2, 18.0, 7.2, 5.6, 23.0, 8.8, "#accent", rot=(22.5, "z", [5, 18, 8])),
        _box(10.4, 18.0, 7.2, 11.8, 23.0, 8.8, "#accent", rot=(-22.5, "z", [11, 18, 8])),
    ]
    if cast:
        e.append(_box(7.6, 24.5, 7.6, 8.4, 31.5, 8.4, "#glow", glow=True))
    return _wrap(tex, e, _display_weapon())


# ---------------------------------------------------------------------------
# 4. CyberHorrorSMP 6 Cursed Relics (CMD 4001 - 4006)
# ---------------------------------------------------------------------------
def build_horror_3d(model_id: str) -> dict:
    if model_id == "cursed_lantern":
        tex = {"metal": "cybercraft:item/mat_obsidian", "accent": "cybercraft:item/mat_blood", "glow": "cybercraft:item/mat_ectoplasm"}
        e = [
            _box(4.0, 2.0, 4.0, 12.0, 3.6, 12.0, "#metal"),
            _box(4.0, 13.0, 4.0, 12.0, 14.6, 12.0, "#metal"),
            _box(6.2, 14.6, 7.2, 9.8, 17.5, 8.8, "#accent"),
            _box(4.2, 3.6, 4.2, 5.2, 13.0, 5.2, "#metal"),
            _box(10.8, 3.6, 4.2, 11.8, 13.0, 5.2, "#metal"),
            _box(4.2, 3.6, 10.8, 5.2, 13.0, 11.8, "#metal"),
            _box(10.8, 3.6, 10.8, 11.8, 13.0, 11.8, "#metal"),
            _box(5.6, 4.5, 5.6, 10.4, 12.0, 10.4, "#glow", glow=True, rot=(45, "y", [8, 8, 8])),
        ]
        return _wrap(tex, e, _display_relic())

    if model_id == "bloodletter_blade":
        tex = {"metal": "cybercraft:item/mat_obsidian", "gold": "cybercraft:item/mat_blood", "glow": "cybercraft:item/mat_crimson"}
        e = [
            _box(6.8, -5.0, 6.8, 9.2, -2.5, 9.2, "#gold"),
            _box(7.2, -2.5, 7.2, 8.8, 5.0, 8.8, "#metal"),
            _box(2.5, 5.0, 6.5, 13.5, 7.4, 9.5, "#gold"),
            _box(6.5, 5.0, 6.0, 9.5, 7.8, 10.0, "#glow", glow=True),
            _box(5.6, 7.4, 7.3, 10.4, 27.5, 8.7, "#metal"),
            _box(6.6, 27.5, 7.4, 9.4, 31.2, 8.6, "#glow", glow=True),
            _box(7.0, 8.0, 6.9, 9.0, 27.0, 9.1, "#glow", glow=True),
        ]
        return _wrap(tex, e, _display_weapon())

    if model_id == "phantom_totem":
        tex = {"metal": "cybercraft:item/mat_gold", "accent": "cybercraft:item/mat_blood", "glow": "cybercraft:item/mat_ectoplasm"}
        e = [
            _box(5.2, 2.5, 6.2, 10.8, 11.5, 9.8, "#metal"),
            _box(4.8, 11.5, 5.8, 11.2, 16.0, 10.2, "#metal"),
            _box(1.0, 8.5, 7.0, 5.2, 14.0, 9.0, "#accent", rot=(22.5, "z", [5, 11, 8])),
            _box(10.8, 8.5, 7.0, 15.0, 14.0, 9.0, "#accent", rot=(-22.5, "z", [11, 11, 8])),
            _box(5.8, 13.0, 5.2, 7.0, 14.2, 10.8, "#glow", glow=True),
            _box(9.0, 13.0, 5.2, 10.2, 14.2, 10.8, "#glow", glow=True),
            _box(6.5, 6.0, 5.5, 9.5, 9.2, 10.5, "#glow", glow=True, rot=(45, "z", [8, 7.6, 8])),
        ]
        return _wrap(tex, e, _display_relic())

    if model_id == "nightmare_crown":
        tex = {"metal": "cybercraft:item/mat_obsidian", "accent": "cybercraft:item/mat_blood", "glow": "cybercraft:item/mat_crimson"}
        e = [
            _box(4.0, 4.0, 4.0, 12.0, 12.0, 12.0, "#metal"),
            _box(4.5, 8.0, 3.5, 11.5, 9.5, 4.2, "#glow", glow=True),
            _box(2.0, 11.0, 6.5, 4.2, 17.5, 9.0, "#accent", rot=(22.5, "z", [4, 12, 8])),
            _box(11.8, 11.0, 6.5, 14.0, 17.5, 9.0, "#accent", rot=(-22.5, "z", [12, 12, 8])),
            _box(6.8, 12.0, 4.2, 9.2, 16.5, 6.2, "#glow", glow=True),
        ]
        disp = _display_relic()
        disp["head"] = {"rotation": [0, 0, 0], "translation": [0, 0.5, 0], "scale": [1.55, 1.55, 1.55]}
        return _wrap(tex, e, disp)

    if model_id == "sanity_elixir":
        tex = {"metal": "cybercraft:item/mat_gold", "accent": "cybercraft:item/mat_water", "glow": "cybercraft:item/mat_ectoplasm"}
        e = [
            _box(4.8, 2.0, 4.8, 11.2, 10.0, 11.2, "#accent"),
            _box(5.4, 2.8, 5.4, 10.6, 8.8, 10.6, "#glow", glow=True),
            _box(6.4, 10.0, 6.4, 9.6, 13.0, 9.6, "#accent"),
            _box(6.6, 13.0, 6.6, 9.4, 15.2, 9.4, "#metal"),
        ]
        return _wrap(tex, e, _display_relic())

    # void_whispers_tome
    tex = {"metal": "cybercraft:item/mat_obsidian", "accent": "cybercraft:item/mat_gold", "glow": "cybercraft:item/mat_void"}
    e = [
        _box(3.5, 2.0, 5.5, 12.5, 14.0, 10.5, "#metal"),
        _box(3.0, 2.0, 5.2, 4.6, 14.0, 10.8, "#accent"),
        _box(11.0, 2.0, 5.2, 12.6, 3.6, 10.8, "#accent"),
        _box(11.0, 12.4, 5.2, 12.6, 14.0, 10.8, "#accent"),
        _box(6.0, 6.0, 4.8, 10.0, 10.0, 11.2, "#glow", glow=True, rot=(45, "z", [8, 8, 8])),
    ]
    return _wrap(tex, e, _display_relic())


def build_3d_model(model_id: str) -> dict:
    if model_id.startswith("hog_"):
        return build_gauntlet_3d(model_id)
    if (model_id in ("inferno_edge", "tidal_trident", "tectonic_hammer", "abyssal_scythe")
            or model_id.startswith("stormcaller_bow")):
        return build_weapon_3d(model_id)
    if (model_id in ("chunk_rod", "protagonist_token", "orbital_stick_cannon")
            or model_id.startswith(("nuke_rod", "stab_rod", "dogs_rod", "stasis_rod"))):
        return build_orbital_3d(model_id)
    if model_id in ("cursed_lantern", "bloodletter_blade", "phantom_totem", "nightmare_crown", "sanity_elixir", "void_whispers_tome"):
        return build_horror_3d(model_id)
    return build_relic_3d(model_id)
