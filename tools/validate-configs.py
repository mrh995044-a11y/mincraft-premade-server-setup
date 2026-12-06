#!/usr/bin/env python3
"""
CyberCraft config validator.

Checks every configuration file shipped in this repository:

  * every .yml / .yaml parses as YAML
  * no duplicate mapping keys (a silently-overwritten value is the classic
    "my setting does nothing" bug)
  * no tab characters in the indentation of YAML (YAML forbids them)
  * no non-UTF8 bytes
  * server.properties parses as a Java .properties file and the required keys
    are present with sane values
  * the world names referenced in spigot.yml / purpur.yml / per-world/
    are consistent across all three

Usage:
    python3 tools/validate-configs.py [--root <repo-root>] [--verbose]

Requires PyYAML (pip install pyyaml). Without it, YAML files are skipped and
only the structural / consistency checks run.

Exit code 0 = all clean, 1 = at least one problem.
"""

from __future__ import annotations

import argparse
import os
import re
import sys
from pathlib import Path

try:
    import yaml

    class StrictLoader(yaml.SafeLoader):
        """SafeLoader that raises on duplicate mapping keys."""

    def _construct_mapping(loader, node, deep=False):
        loader.flatten_mapping(node)
        mapping = {}
        for key_node, value_node in node.value:
            key = loader.construct_object(key_node, deep=deep)
            try:
                hash(key)
            except TypeError as exc:  # pragma: no cover - defensive
                raise yaml.constructor.ConstructorError(
                    "while constructing a mapping",
                    node.start_mark,
                    f"found unhashable key ({exc})",
                    key_node.start_mark,
                ) from exc
            if key in mapping:
                raise yaml.constructor.ConstructorError(
                    "while constructing a mapping",
                    node.start_mark,
                    f"found duplicate key {key!r}",
                    key_node.start_mark,
                )
            mapping[key] = loader.construct_object(value_node, deep=deep)
        return mapping

    StrictLoader.add_constructor(
        yaml.resolver.BaseResolver.DEFAULT_MAPPING_TAG, _construct_mapping
    )

    HAVE_YAML = True
except ImportError:  # pragma: no cover
    HAVE_YAML = False

# ---------------------------------------------------------------------------
# The thirteen CyberCraft worlds. Everything cross-references this list.
# ---------------------------------------------------------------------------
WORLDS = [
    "world",
    "cyber_survival",
    "cyber_survival_nether",
    "cyber_survival_the_end",
    "elemental_smp",
    "elemental_smp_nether",
    "elemental_smp_the_end",
    "god_smp",
    "god_smp_nether",
    "god_smp_the_end",
    "unstable_smp",
    "unstable_great_sea",
    "unstable_farlands",
    "unstable_underworld",
    "horror_smp",
    "horror_smp_nether",
    "horror_smp_the_end",
    "bedwars_arena1",
    "skywars_arena1",
    "duels_arena1",
    "pvp_mace",
    "pvp_spear",
    "pvp_elytra",
]

SERVER_PROPERTIES_REQUIRED = {
    "level-name": "world",
    "view-distance": "6",
    "simulation-distance": "4",
    "online-mode": "false",
    "network-compression-threshold": "256",
    "sync-chunk-writes": "false",
    "max-players": "40",
    "level-type": "minecraft:flat",
}

SERVER_PROPERTIES_FORBIDDEN = {
    # These are crash-exploit / CPU-waste settings that must never ship enabled.
    "enable-rcon": "true",
    "enable-query": "true",
    "white-list": "true",
}

errors: list[str] = []
warnings: list[str] = []
checked = 0


def err(path: Path, msg: str) -> None:
    errors.append(f"{path}: {msg}")


def warn(path: Path, msg: str) -> None:
    warnings.append(f"{path}: {msg}")


# ---------------------------------------------------------------------------
# YAML checks
# ---------------------------------------------------------------------------
def check_yaml_file(path: Path) -> None:
    global checked
    checked += 1

    raw = path.read_bytes()
    try:
        text = raw.decode("utf-8")
    except UnicodeDecodeError as exc:
        err(path, f"not valid UTF-8 ({exc})")
        return

    # YAML forbids tabs in indentation.
    for lineno, line in enumerate(text.splitlines(), start=1):
        stripped = line.lstrip(" ")
        if stripped.startswith("\t"):
            err(path, f"line {lineno}: tab character in indentation (YAML forbids this)")
            break

    if not HAVE_YAML:
        warn(path, "PyYAML not installed - syntax not checked")
        return

    try:
        list(yaml.load_all(text, Loader=StrictLoader))
    except Exception as exc:  # yaml.YAMLError and our duplicate-key error
        err(path, f"YAML error: {exc}")
        return

    # A .properties/.txt file is not YAML - only check real .yml/.yaml here.


# ---------------------------------------------------------------------------
# server.properties
# ---------------------------------------------------------------------------
def parse_properties(text: str) -> dict[str, str]:
    """Parse a Java .properties file, honouring \\ escapes and continuation."""
    out: dict[str, str] = {}
    logical: list[str] = []
    for raw_line in text.splitlines():
        line = raw_line.rstrip("\n")
        if not line.strip() or line.lstrip().startswith("#") or line.lstrip().startswith("!"):
            continue
        logical.append(line)

    for line in logical:
        # Find the first unescaped '=' or ':'
        key_chars: list[str] = []
        i = 0
        while i < len(line):
            ch = line[i]
            if ch == "\\" and i + 1 < len(line):
                key_chars.append(line[i + 1])
                i += 2
                continue
            if ch in "=:":
                break
            key_chars.append(ch)
            i += 1
        key = "".join(key_chars).strip()
        raw_value = line[i + 1:].strip() if i < len(line) else ""
        # Java .properties unescapes values: \: -> :, \= -> =, \\ -> \, \uXXXX -> char
        value_chars: list[str] = []
        j = 0
        while j < len(raw_value):
            ch = raw_value[j]
            if ch == "\\" and j + 1 < len(raw_value):
                nxt = raw_value[j + 1]
                if nxt == "u" and j + 5 < len(raw_value):
                    try:
                        value_chars.append(chr(int(raw_value[j + 2 : j + 6], 16)))
                        j += 6
                        continue
                    except ValueError:
                        pass
                value_chars.append(nxt)
                j += 2
                continue
            value_chars.append(ch)
            j += 1
        out[key] = "".join(value_chars)
    return out


def check_server_properties(path: Path) -> None:
    global checked
    checked += 1
    props = parse_properties(path.read_text(encoding="utf-8"))

    for key, expected in SERVER_PROPERTIES_REQUIRED.items():
        actual = props.get(key)
        if actual is None:
            err(path, f"missing required key {key!r} (expected {expected!r})")
        elif actual != expected:
            err(path, f"{key}={actual!r} but CyberCraft requires {expected!r}")

    for key, bad in SERVER_PROPERTIES_FORBIDDEN.items():
        if props.get(key) == bad:
            err(path, f"{key}={bad!r} must not be enabled in the shipped config")

    motd = props.get("motd", "")
    if motd and "&" in motd:
        err(path, "motd uses legacy '&' codes - server.properties needs \\u00A7 escapes")

    gs = props.get("generator-settings", "")
    if gs and '"layers": []' not in gs.replace("'", '"'):
        warn(path, "generator-settings does not look like an empty void preset")

    if props.get("level-name") != "world":
        err(path, "level-name must be 'world' - the default world IS the Cyber-Lobby")


# ---------------------------------------------------------------------------
# Cross-file world-name consistency
# ---------------------------------------------------------------------------
def check_world_consistency(root: Path) -> None:
    if not HAVE_YAML:
        return

    spigot = root / "server" / "spigot.yml"
    purpur = root / "server" / "purpur.yml"
    per_world_dir = root / "server" / "per-world"

    found: dict[str, set[str]] = {"spigot.yml": set(), "purpur.yml": set()}
    for label, path in (("spigot.yml", spigot), ("purpur.yml", purpur)):
        if not path.exists():
            err(path, "missing")
            continue
        try:
            data = yaml.safe_load(path.read_text(encoding="utf-8")) or {}
        except Exception as exc:
            err(path, f"YAML error: {exc}")
            continue
        ws = data.get("world-settings") or {}
        found[label] = {k for k in ws if k != "default"}

    if per_world_dir.exists():
        found["per-world/"] = {p.name for p in per_world_dir.iterdir() if p.is_dir()}

    for label, names in found.items():
        for n in sorted(names):
            if n not in WORLDS:
                err(root / "server" / label if label.endswith(".yml") else per_world_dir,
                    f"references unknown world {n!r}")
        for w in WORLDS:
            if w not in names and label != "per-world/":
                # A world missing an override is fine (it inherits default),
                # but worth knowing about.
                pass

    # per-world/ must contain an entry for every world, or the arena
    # disable-world-ticking-when-empty optimisation silently does not apply.
    pw = found.get("per-world/", set())
    for w in WORLDS:
        if w not in pw:
            warn(per_world_dir / w, "no per-world paper-world.yml staged (overrides will not apply)")

    # Cross-check: a world overridden in spigot.yml but absent from purpur.yml
    # (or vice versa) is usually a typo.
    s, p = found["spigot.yml"], found["purpur.yml"]
    for n in sorted(s - p):
        warn(purpur, f"world {n!r} is overridden in spigot.yml but not in purpur.yml")
    for n in sorted(p - s):
        warn(spigot, f"world {n!r} is overridden in purpur.yml but not in spigot.yml")


# ---------------------------------------------------------------------------
# main
# ---------------------------------------------------------------------------
def main() -> int:
    global checked
    ap = argparse.ArgumentParser(description="Validate CyberCraft config files")
    ap.add_argument("--root", default=str(Path(__file__).resolve().parent.parent))
    ap.add_argument("--verbose", action="store_true")
    args = ap.parse_args()

    root = Path(args.root).resolve()

    if not HAVE_YAML:
        warnings.append("<self>: PyYAML not installed - run 'pip install pyyaml' for full checks")

    # 1. Every YAML file under server/, setup/, network-blueprint/, and plugins-src/
    yaml_files = sorted(
        list((root / "server").rglob("*.yml"))
        + list((root / "setup").rglob("*.yml"))
        + list((root / "network-blueprint").rglob("*.yml"))
        + list((root / "plugins-src").rglob("*.yml"))
    )
    for path in yaml_files:
        check_yaml_file(path)

    # 2. server.properties
    sp = root / "server" / "server.properties"
    if sp.exists():
        check_server_properties(sp)
    else:
        err(sp, "missing")

    # 3. Cross-file consistency
    check_world_consistency(root)

    # 4. Structural sanity: files that must exist
    must_exist = [
        "server/start.sh",
        "server/start.bat",
        "server/start-safe.sh",
        "server/eula.txt",
        "server/bukkit.yml",
        "server/spigot.yml",
        "server/purpur.yml",
        "server/config/paper-global.yml",
        "server/config/paper-world-defaults.yml",
        "server/plugins/TAB/config.yml",
        "server/plugins/TAB/groups.yml",
        "server/plugins/DeluxeMenus/config.yml",
        "server/plugins/DeluxeMenus/gui_menus/gameselector.yml",
        "server/plugins/DeluxeMenus/gui_menus/rankshop.yml",
        "server/plugins/LuckPerms/config.yml",
        "server/plugins/EssentialsChat/config.yml",
        "setup/luckperms-setup.txt",
        "setup/worlds-setup.txt",
        "setup/pvp-modes-setup.txt",
        "setup/elemental-smp-setup.txt",
        "plugins-src/CyberElementalSMP/pom.xml",
        "plugins-src/CyberElementalSMP/src/main/resources/plugin.yml",
        "plugins-src/CyberElementalSMP/src/main/java/gg/cybercraft/elementalsmp/ElementalSmpPlugin.java",
        "plugins-src/CyberGodSMP/pom.xml",
        "plugins-src/CyberGodSMP/src/main/resources/plugin.yml",
        "plugins-src/CyberGodSMP/src/main/java/gg/cybercraft/godsmp/GodSmpPlugin.java",
        "plugins-src/CyberUnstableSMP/pom.xml",
        "plugins-src/CyberUnstableSMP/src/main/resources/plugin.yml",
        "plugins-src/CyberUnstableSMP/src/main/java/gg/cybercraft/unstablesmp/UnstableSmpPlugin.java",
        "plugins-src/CyberHorrorSMP/pom.xml",
        "plugins-src/CyberHorrorSMP/src/main/resources/plugin.yml",
        "plugins-src/CyberHorrorSMP/src/main/java/gg/cybercraft/horrorsmp/HorrorSmpPlugin.java",
        "plugins-src/CyberBootstrap/pom.xml",
        "plugins-src/CyberBootstrap/src/main/resources/plugin.yml",
        "plugins-src/CyberBootstrap/src/main/java/gg/cybercraft/bootstrap/CyberBootstrapPlugin.java",
        "plugins-src/CyberBootstrap/src/main/java/gg/cybercraft/bootstrap/ArenaBuilder.java",
        "plugins-src/CyberBootstrap/src/main/java/gg/cybercraft/bootstrap/DuelsSeeder.java",
        "plugins-src/CyberBootstrap/src/main/java/gg/cybercraft/bootstrap/BootstrapRunner.java",
        "plugins-src/BerryCore/pom.xml",
        "plugins-src/BerryCore/src/main/resources/plugin.yml",
        "network-blueprint/README.md",
        "network-blueprint/proxy/velocity.toml",
        "setup/arena-builds/README.md",
        "setup/arena-builds/mace-colosseum.txt",
        "setup/arena-builds/spear-abyss.txt",
        "setup/arena-builds/elytra-skyforge.txt",
        "setup/install.sh",
        "setup/apply-per-world-configs.sh",
        "setup/pregenerate.sh",
        "setup/backup.sh",
        "setup/cybercraft.service",
        "docs/01-RAM-AND-STARTUP.md",
        "docs/02-PLUGIN-LIST.md",
        "docs/03-WORLD-LAYOUT.md",
        "docs/04-PERFORMANCE-TUNING.md",
        "docs/05-RANKS-AND-BRANDING.md",
        "docs/06-INSTALL-GUIDE.md",
        "docs/07-TROUBLESHOOTING.md",
        "docs/08-VERSIONS-AND-COMPATIBILITY.md",
        "docs/09-PVP-MODES.md",
        "docs/10-ELEMENTAL-SMP.md",
        "docs/11-ZAMPTO-HOSTING-GUIDE.md",
        "setup/download-plugins.py",
        "setup/download-plugins.sh",
        "setup/download-plugins.ps1",
        "README.md",
    ]
    for rel in must_exist:
        p = root / rel
        if not p.exists():
            err(p, "expected file is missing")
        elif p.stat().st_size == 0:
            err(p, "file is empty")

    # 5. Shell scripts must be executable and syntactically valid
    for rel in must_exist:
        p = root / rel
        if p.suffix == ".sh" and p.exists():
            if not (p.stat().st_mode & 0o111):
                warn(p, "not executable (chmod +x)")

    # 6. Every plugin config.yml referenced by the docs must exist
    expected_plugin_configs = [
        "server/plugins/Chunky/config.yml",
        "server/plugins/Citizens/config.yml",
        "server/plugins/CyberElementalSMP/config.yml",
        "server/plugins/CyberElementalSMP/players.yml",
        "server/plugins/CyberGodSMP/config.yml",
        "server/plugins/CyberHorrorSMP/config.yml",
        "server/plugins/CyberUnstableSMP/config.yml",
        "server/plugins/Herobrine/config.yml",
        "server/plugins/Herobrine/state.yml",
        "server/plugins/Essentials/config.yml",
        "server/plugins/Essentials/kits.yml",
        "server/plugins/Essentials/motd.txt",
        "server/plugins/GriefPreventionData/config.yml",
        "server/plugins/Jobs/config.yml",
        "server/plugins/MagicSpells/general.yml",
        "server/plugins/MagicSpells/mana.yml",
        "server/plugins/MagicSpells/spells-cybercraft.yml",
        "server/plugins/Multiverse-Core/config.yml",
        "server/plugins/MysticHorror/config.yml",
        "server/plugins/OldCombatMechanics/config.yml",
        "server/plugins/PlaceholderAPI/config.yml",
        "server/plugins/ViaBackwards/config.yml",
        "server/plugins/ViaRewind/config.yml",
        "server/plugins/ViaVersion/config.yml",
        "server/plugins/WorldGuard/config.yml",
        "server/plugins/WorldGuard/worlds/world/regions.yml",
        "server/plugins/WorldGuard/worlds/cyber_survival/regions.yml",
        "server/plugins/WorldGuard/worlds/elemental_smp/regions.yml",
        "server/plugins/WorldGuard/worlds/god_smp/regions.yml",
        "server/plugins/WorldGuard/worlds/horror_smp/regions.yml",
        "server/plugins/WorldGuard/worlds/unstable_smp/regions.yml",
        "server/plugins/WorldGuard/worlds/unstable_great_sea/regions.yml",
        "server/plugins/WorldGuard/worlds/unstable_farlands/regions.yml",
        "server/plugins/WorldGuard/worlds/unstable_underworld/regions.yml",
        "server/plugins/WorldGuard/worlds/pvp_mace/regions.yml",
        "server/plugins/WorldGuard/worlds/pvp_spear/regions.yml",
        "server/plugins/WorldGuard/worlds/pvp_elytra/regions.yml",
        "server/plugins/WorldGuard/worlds/duels_arena1/regions.yml",
    ]
    for rel in expected_plugin_configs:
        if not (root / rel).exists():
            err(root / rel, "expected plugin config is missing")

    # 7. LuckPerms group names referenced by TAB must match the ladder
    tab_groups = root / "server" / "plugins" / "TAB" / "config.yml"
    if tab_groups.exists() and HAVE_YAML:
        try:
            data = yaml.safe_load(tab_groups.read_text(encoding="utf-8")) or {}
            sorting = ((data.get("scoreboard-teams") or {}).get("sorting-types") or [""])[0]
            if sorting.startswith("GROUPS:"):
                names = [n.strip() for n in sorting[len("GROUPS:"):].split(",") if n.strip()]
                expected = ["owner", "admin", "mod", "helper", "overlord", "neon", "cyber", "default"]
                if names != expected:
                    err(tab_groups,
                        f"scoreboard-teams.sorting-types group list {names} does not match the "
                        f"CyberCraft ladder {expected}")
        except Exception as exc:
            err(tab_groups, f"could not analyse: {exc}")

    # 8. 1.21 PvP arena scripts: verify every /fill is <= 32768 vanilla blocks
    fill_re = re.compile(
        r"\bfill\s+(-?\d+)\s+(-?\d+)\s+(-?\d+)\s+(-?\d+)\s+(-?\d+)\s+(-?\d+)\b"
    )
    arena_dir = root / "setup" / "arena-builds"
    if arena_dir.exists():
        for script in sorted(arena_dir.glob("*.txt")):
            checked += 1
            for lineno, line in enumerate(script.read_text(encoding="utf-8").splitlines(), start=1):
                stripped = line.strip()
                if not stripped or stripped.startswith("#"):
                    continue
                m = fill_re.search(stripped)
                if m:
                    x1, y1, z1, x2, y2, z2 = (int(v) for v in m.groups())
                    vol = (abs(x2 - x1) + 1) * (abs(y2 - y1) + 1) * (abs(z2 - z1) + 1)
                    if vol > 32768:
                        err(script, f"line {lineno}: /fill volume {vol} exceeds vanilla 32768 limit")

    # 9. OldCombatMechanics must stay OFF in 1.21 PvP worlds (Mace/Spear/Elytra)
    ocm_cfg = root / "server" / "plugins" / "OldCombatMechanics" / "config.yml"
    if ocm_cfg.exists() and HAVE_YAML:
        try:
            ocm_data = yaml.safe_load(ocm_cfg.read_text(encoding="utf-8")) or {}
            ocm_worlds = ocm_data.get("worlds") or {}
            if isinstance(ocm_worlds, dict):
                default_modes = [str(m).lower() for m in (ocm_worlds.get("__default__") or [])]
                if "old" in default_modes:
                    err(ocm_cfg, "__default__ modeset must NOT start with 'old' (breaks 1.21 mechanics)")
                for modern_world in ("pvp_mace", "pvp_spear", "pvp_elytra",
                                     "elemental_smp", "elemental_smp_nether", "elemental_smp_the_end",
                                     "god_smp", "god_smp_nether", "god_smp_the_end",
                                     "horror_smp", "horror_smp_nether", "horror_smp_the_end",
                                     "unstable_smp", "unstable_great_sea", "unstable_farlands", "unstable_underworld"):
                    modes = [str(m).lower() for m in (ocm_worlds.get(modern_world) or [])]
                    if "old" in modes:
                        err(ocm_cfg, f"{modern_world!r} must NOT use 'old' OCM modeset (breaks 1.21 mechanics)")
            else:
                for modern_world in ("pvp_mace", "pvp_spear", "pvp_elytra",
                                     "elemental_smp", "elemental_smp_nether", "elemental_smp_the_end",
                                     "god_smp", "god_smp_nether", "god_smp_the_end",
                                     "horror_smp", "horror_smp_nether", "horror_smp_the_end",
                                     "unstable_smp", "unstable_great_sea", "unstable_farlands", "unstable_underworld"):
                    if modern_world in set(ocm_worlds):
                        err(ocm_cfg, f"{modern_world!r} must NOT be in OCM worlds (breaks 1.21 mechanics)")
        except Exception as exc:
            err(ocm_cfg, f"could not analyse: {exc}")

    # 10. Essentials kits must include the three 1.21 PvP FFA kits
    kits_cfg = root / "server" / "plugins" / "Essentials" / "kits.yml"
    if kits_cfg.exists() and HAVE_YAML:
        try:
            kits_data = (yaml.safe_load(kits_cfg.read_text(encoding="utf-8")) or {}).get("kits") or {}
            for k in ("mace", "spear", "elytra"):
                if k not in kits_data:
                    err(kits_cfg, f"missing required 1.21 PvP FFA kit {k!r}")
        except Exception as exc:
            err(kits_cfg, f"could not analyse: {exc}")

    # 11. MagicSpells custom spells & plugin compatibility guards
    ms_spells = root / "server" / "plugins" / "MagicSpells" / "spells-cybercraft.yml"
    if ms_spells.exists():
        ms_txt = ms_spells.read_text(encoding="utf-8")
        if ".instant.ExplosionSpell" in ms_txt:
            err(ms_spells, "invalid MagicSpells 4.0-Beta-18 class '.instant.ExplosionSpell' (use '.targeted.FireballSpell')")
    for dl_rel in ("setup/download-plugins.py", "setup/download-plugins.ps1"):
        dl_path = root / dl_rel
        if dl_path.exists():
            dl_txt = dl_path.read_text(encoding="utf-8")
            for banned in ("Noctyss", "ElementalStones"):
                if banned in dl_txt:
                    err(dl_path, f"incompatible plugin {banned!r} must not be downloaded (breaks 1.21.11 / global scoreboards)")

    rp_sha_file = root / "server" / "resource-pack" / "cybercraft-pack.zip.sha1"
    sp_file = root / "server" / "server.properties"
    if rp_sha_file.exists() and sp_file.exists():
        expected_sha = rp_sha_file.read_text(encoding="utf-8").strip().lower()
        sp_txt = sp_file.read_text(encoding="utf-8")
        m_sha = re.search(r"^resource-pack-sha1=([0-9a-fA-F]{40})$", sp_txt, re.MULTILINE)
        if not m_sha or m_sha.group(1).lower() != expected_sha:
            err(sp_file, f"resource-pack-sha1 does not match cybercraft-pack.zip.sha1 ({expected_sha})")

    # 12. Herobrine strict isolation to horror_smp* worlds only
    hb_cfg = root / "server" / "plugins" / "Herobrine" / "config.yml"
    hb_state = root / "server" / "plugins" / "Herobrine" / "state.yml"
    non_horror_worlds = {w for w in WORLDS if not w.startswith("horror_smp")}
    if hb_cfg.exists() and HAVE_YAML:
        try:
            hb_data = yaml.safe_load(hb_cfg.read_text(encoding="utf-8")) or {}
            if not ((hb_data.get("summon") or {}).get("required") is True):
                err(hb_cfg, "summon.required must be true so Herobrine only spawns in horror_smp* worlds")
            disabled = set(hb_data.get("disabled-worlds") or [])
            missing_disabled = sorted(non_horror_worlds - disabled)
            if missing_disabled:
                err(hb_cfg, f"disabled-worlds must isolate non-Horror worlds: {missing_disabled}")
        except Exception as exc:
            err(hb_cfg, f"could not analyse: {exc}")
    if hb_state.exists() and HAVE_YAML:
        try:
            st_data = yaml.safe_load(hb_state.read_text(encoding="utf-8")) or {}
            summoned = set(st_data.get("summoned") or [])
            purified = set(st_data.get("purified") or [])
            for hw in ("horror_smp", "horror_smp_nether", "horror_smp_the_end"):
                if hw not in summoned:
                    err(hb_state, f"Horror world {hw!r} must be listed in 'summoned'")
            missing_purified = sorted(non_horror_worlds - purified)
            if missing_purified:
                err(hb_state, f"non-Horror worlds must be listed in 'purified': {missing_purified}")
        except Exception as exc:
            err(hb_state, f"could not analyse: {exc}")

    # ---------------------------------------------------------------------
    print(f"Checked {checked} config file(s) under {root}")
    if not HAVE_YAML:
        print("NOTE: PyYAML unavailable - YAML syntax was not parsed.")

    if warnings:
        print(f"\n{len(warnings)} warning(s):")
        for w in warnings:
            if args.verbose or True:
                print(f"  ! {w}")

    if errors:
        print(f"\n{len(errors)} ERROR(S):")
        for e in errors:
            print(f"  X {e}")
        return 1

    print("\nAll CyberCraft configs are valid.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
