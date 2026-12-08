#!/usr/bin/env python3
"""
CyberCraft official plugin & server downloader.

Downloads Purpur 1.21.11 plus ALL 30 external API-accessible official plugin
jars straight from PurpurMC, LuckPerms metadata, GitHub Releases, Modrinth,
Hangar, and official Jenkins servers, pre-installs the 5 PlaceholderAPI
expansions, and compiles all 5 custom Java 21 plugins when Maven + JDK 21
are available.

Usage:
    python3 setup/download-plugins.py [server_dir] [--no-temp] [--skip-purpur]
"""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

UA = "CyberCraft-Setup/1.0 (+https://github.com/mrh995044-a11y/mincraft-premade-server-setup)"
MIN_JAR_BYTES = 1024  # catch empty or tiny error files


def http_get_json(url: str) -> dict | list:
    headers = {"User-Agent": UA, "Accept": "application/json"}
    if url.startswith("https://api.github.com/"):
        token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN")
        if token:
            headers["Authorization"] = f"Bearer {token.strip()}"
            headers["X-GitHub-Api-Version"] = "2022-11-28"
    last_exc: Exception | None = None
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers=headers)
            with urllib.request.urlopen(req, timeout=30) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as exc:
            last_exc = exc
            if exc.code not in (429, 500, 502, 503, 504) or attempt == 3:
                raise
        except urllib.error.URLError as exc:
            last_exc = exc
            if attempt == 3:
                raise
        time.sleep(2 ** attempt)
    assert last_exc is not None
    raise last_exc


def download_file(url: str, dest: Path) -> None:
    tmp = dest.with_suffix(dest.suffix + ".part")
    last_exc: Exception | None = None
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA})
            with urllib.request.urlopen(req, timeout=90) as resp, open(tmp, "wb") as out:
                shutil.copyfileobj(resp, out)
            size = tmp.stat().st_size
            with open(tmp, "rb") as chk:
                magic = chk.read(2)
            if size < MIN_JAR_BYTES or magic != b"PK":
                tmp.unlink(missing_ok=True)
                raise RuntimeError(f"Downloaded file from {url} is not a valid JAR/ZIP (size={size}, magic={magic!r})")
            tmp.replace(dest)
            return
        except urllib.error.HTTPError as exc:
            last_exc = exc
            tmp.unlink(missing_ok=True)
            if exc.code not in (429, 500, 502, 503, 504) or attempt == 3:
                raise
        except (urllib.error.URLError, TimeoutError, RuntimeError) as exc:
            last_exc = exc
            tmp.unlink(missing_ok=True)
            if attempt == 3:
                raise
        time.sleep(2 ** attempt)
    assert last_exc is not None
    raise last_exc


def github_release_assets(repo: str) -> list[tuple[str, str]]:
    data = http_get_json(f"https://api.github.com/repos/{repo}/releases/latest")
    return [(a["name"], a["browser_download_url"]) for a in data.get("assets", [])]


def pick_github_asset(repo: str, pattern: str, exclude: str | None = None) -> tuple[str, str]:
    rx = re.compile(pattern)
    ex = re.compile(exclude) if exclude else None
    for name, url in github_release_assets(repo):
        if rx.fullmatch(name) and (ex is None or not ex.search(name)):
            return name, url
    # Fallback: some projects (e.g. Zrips/CMILib) tag newer releases without JAR assets
    releases = http_get_json(f"https://api.github.com/repos/{repo}/releases?per_page=10")
    for rel in releases:
        for a in rel.get("assets", []):
            name = a["name"]
            if rx.fullmatch(name) and (ex is None or not ex.search(name)):
                return name, a["browser_download_url"]
    raise RuntimeError(f"No matching asset /{pattern}/ in {repo}")


def pick_github_tag_asset(repo: str, tag: str, pattern: str) -> tuple[str, str]:
    rx = re.compile(pattern)
    data = http_get_json(f"https://api.github.com/repos/{repo}/releases/tags/{tag}")
    for a in data.get("assets", []):
        if rx.fullmatch(a["name"]):
            return a["name"], a["browser_download_url"]
    raise RuntimeError(f"No matching asset /{pattern}/ in {repo} tag {tag}")


PAPI_EXPANSION_FALLBACKS: dict[str, tuple[str, str]] = {
    "Vault": ("Expansion-Vault-1.8.3.jar", "https://dl.placeholderapi.com/Expansion-Vault-1.8.3.jar"),
    "Player": ("PAPI-Expansion-Player_R5xV754.jar", "https://dl.placeholderapi.com/PAPI-Expansion-Player_R5xV754.jar"),
    "Server": ("PAPI-Expansion-Server-2.7.3.jar", "https://dl.placeholderapi.com/PAPI-Expansion-Server-2.7.3.jar"),
    "Statistic": ("PAPI-Expansion-Statistic-2.0.2.jar", "https://dl.placeholderapi.com/PAPI-Expansion-Statistic-2.0.2.jar"),
    "Essentials": ("PAPI-Expansion-Essentials_EY69iDy.jar", "https://dl.placeholderapi.com/PAPI-Expansion-Essentials_EY69iDy.jar"),
}


def download_papi_expansions(expansions_dir: Path, report_failure: callable) -> None:
    expansions_dir.mkdir(parents=True, exist_ok=True)
    index: dict[str, dict] = {}
    try:
        raw = http_get_json("https://api.extendedclip.com/v2/")
        if isinstance(raw, dict):
            index = raw
    except Exception:
        index = {}

    for name, fallback in PAPI_EXPANSION_FALLBACKS.items():
        try:
            url = fallback[1]
            fname = fallback[0]
            entry = index.get(name) or {}
            versions = entry.get("versions") or []
            if versions and versions[0].get("url"):
                url = versions[0]["url"]
                fname = url.rsplit("/", 1)[-1] or fname
            print(f"[GET ] PAPI Expansion {name}...")
            download_file(url, expansions_dir / fname)
            print(f"  OK   {fname}")
        except Exception as exc:
            report_failure(f"PAPI Expansion {name}: {exc}")


def pick_modrinth_jar(slug: str, prefer_mc: tuple[str, ...] = ("1.21.11", "1.21.10", "1.21.8", "1.21.4", "1.21.1", "1.21")) -> tuple[str, str]:
    versions = http_get_json(f"https://api.modrinth.com/v2/project/{slug}/version")
    bukkit_loaders = {"paper", "purpur", "spigot", "bukkit"}
    candidates = [
        v for v in versions
        if bukkit_loaders.intersection(v.get("loaders", [])) and v.get("files")
    ]
    chosen = None
    for mc in prefer_mc:
        for v in candidates:
            if mc in v.get("game_versions", []):
                chosen = v
                break
        if chosen:
            break
    if not chosen:
        for v in candidates:
            if any(gv.startswith("1.21") or gv.startswith("1.20") for gv in v.get("game_versions", [])):
                chosen = v
                break
    if not chosen and candidates:
        chosen = candidates[0]
    if not chosen:
        raise RuntimeError(f"No Paper/Bukkit version found on Modrinth for {slug}")
    files = chosen["files"]
    primary = next((f for f in files if f.get("primary")), files[0])
    return primary["filename"], primary["url"]


def pick_hangar_jar(slug: str) -> tuple[str, str]:
    data = http_get_json(f"https://hangar.papermc.io/api/v1/projects/{slug}/versions?limit=15")
    for ver in data.get("result", []):
        dl = ver.get("downloads", {}).get("PAPER")
        if not dl:
            continue
        url = dl.get("downloadUrl") or dl.get("externalUrl")
        if url:
            fname = (dl.get("fileInfo") or {}).get("name") or f"{slug}-{ver.get('name', 'latest')}.jar"
            return fname, url
    raise RuntimeError(f"No PAPER download found on Hangar for {slug}")


def pick_citizens2_1_21_11() -> tuple[str, str]:
    """Return the last Citizens2 build containing v1_21_R7 (Minecraft 1.21.11).

    Citizens2 dropped v1_21_R7 from its default spigot-release CI profile in
    build #4251 (moving to 26.1+ only), and ci.citizensnpcs.co blocks /api/json.
    """
    primary = (
        "Citizens-2.0.43-b4250.jar",
        "https://ci.citizensnpcs.co/job/Citizens2/4250/artifact/dist/target/Citizens-2.0.43-b4250.jar",
    )
    req = urllib.request.Request(primary[1], method="HEAD", headers={"User-Agent": UA})
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            if resp.status == 200:
                return primary
    except Exception:
        pass
    # Fallback: parse latest build number from the v1_21_R7 module page HTML
    mod_url = "https://ci.citizensnpcs.co/job/Citizens2/net.citizensnpcs$citizens-v1_21_R7/"
    html_req = urllib.request.Request(mod_url, headers={"User-Agent": UA})
    with urllib.request.urlopen(html_req, timeout=20) as resp:
        html = resp.read().decode("utf-8", errors="ignore")
    m = re.search(r"/job/Citizens2/net\.citizensnpcs\$citizens-v1_21_R7/(\d+)/", html)
    if not m:
        return primary
    build = m.group(1)
    build_url = f"https://ci.citizensnpcs.co/job/Citizens2/{build}/"
    build_req = urllib.request.Request(build_url, headers={"User-Agent": UA})
    with urllib.request.urlopen(build_req, timeout=20) as resp:
        bhtml = resp.read().decode("utf-8", errors="ignore")
    art = re.search(r'artifact/(dist/target/(Citizens-[^"\']+\.jar))', bhtml)
    if art:
        return art.group(2), f"https://ci.citizensnpcs.co/job/Citizens2/{build}/artifact/{art.group(1)}"
    return primary


def build_maven_plugin(repo_root: Path, plugins_dir: Path, name: str) -> bool:
    src = repo_root / "plugins-src" / name
    mvn = shutil.which("mvn")
    if not src.is_dir() or not mvn:
        return False
    jar_name = f"{name}-1.0.0.jar"
    print(f"[BUILD] {jar_name} via Maven...")
    res = subprocess.run([mvn, "-B", "-q", "clean", "package"], cwd=str(src))
    if res.returncode != 0:
        raise RuntimeError(f"Maven build failed for {name}")
    jar = src / "target" / jar_name
    if not jar.is_file():
        raise RuntimeError(f"Expected built jar not found: {jar}")
    shutil.copy2(jar, plugins_dir / jar.name)
    print(f"  OK   {jar.name}")
    return True


def main() -> int:
    parser = argparse.ArgumentParser(description="Download Purpur + official CyberCraft plugin jars")
    parser.add_argument("target", nargs="?", default="./cybercraft-server", help="Server directory (default: ./cybercraft-server)")
    parser.add_argument("--no-temp", action="store_true", help="Skip temporary tools (Chunky)")
    parser.add_argument("--skip-purpur", action="store_true", help="Skip downloading purpur.jar")
    parser.add_argument("--skip-build", action="store_true", help="Skip local Maven build of custom plugins")
    parser.add_argument("--allow-partial", action="store_true", help="Exit 0 even if an external mirror fails")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent
    target_dir = Path(args.target).resolve()
    plugins_dir = target_dir / "plugins"
    plugins_dir.mkdir(parents=True, exist_ok=True)

    failures: list[str] = []

    def report_failure(msg: str) -> None:
        failures.append(msg)
        print(f"  FAIL {msg}", file=sys.stderr)
        if os.environ.get("GITHUB_ACTIONS") == "true":
            print(f"::error::{msg}", file=sys.stderr)

    if not args.skip_purpur:
        try:
            print("[GET ] purpur.jar (Purpur 1.21.11)")
            download_file("https://api.purpurmc.org/v2/purpur/1.21.11/latest/download", target_dir / "purpur.jar")
            print("  OK   purpur.jar")
        except Exception as exc:
            report_failure(f"purpur.jar: {exc}")

    # Custom Java 21 plugins (build locally if Maven + JDK 21 are installed)
    if not args.skip_build:
        for custom_name in ("CyberElementalSMP", "CyberGodSMP", "CyberUnstableSMP", "CyberHorrorSMP", "CyberBootstrap"):
            try:
                built = build_maven_plugin(repo_root, plugins_dir, custom_name)
                if not built:
                    print(f"[SKIP] {custom_name}-1.0.0.jar (mvn not found — grab from GitHub Actions bundle or run 'mvn clean package')")
            except Exception as exc:
                report_failure(f"{custom_name}: {exc}")

    # Define download tasks: (label, resolver_callable)
    tasks: list[tuple[str, callable]] = [
        ("LuckPerms", lambda: (
            f"LuckPerms-Bukkit.jar",
            http_get_json("https://metadata.luckperms.net/data/all")["downloads"]["bukkit"],
        )),
        ("Vault", lambda: pick_github_asset("MilkBowl/Vault", r"Vault\.jar")),
        ("EssentialsX", lambda: pick_github_asset("EssentialsX/Essentials", r"EssentialsX-[\d.]+\.jar")),
        ("EssentialsXChat", lambda: pick_github_asset("EssentialsX/Essentials", r"EssentialsXChat-[\d.]+\.jar")),
        ("PlaceholderAPI", lambda: pick_github_asset("PlaceholderAPI/PlaceholderAPI", r"PlaceholderAPI-[\d.]+\.jar")),
        ("ProtocolLib", lambda: pick_github_tag_asset("dmulloy2/ProtocolLib", "dev-build", r"ProtocolLib\.jar")),
        ("Multiverse-Core", lambda: pick_github_asset("Multiverse/Multiverse-Core", r"multiverse-core-[\d.]+\.jar")),
        ("Multiverse-Inventories", lambda: pick_github_asset("Multiverse/Multiverse-Inventories", r"multiverse-inventories-[\d.]+\.jar")),
        ("WorldGuard", lambda: pick_modrinth_jar("worldguard")),
        ("GriefPrevention", lambda: pick_modrinth_jar("griefprevention")),
        ("ViaVersion", lambda: pick_github_asset("ViaVersion/ViaVersion", r"ViaVersion-[\d.]+\.jar")),
        ("ViaBackwards", lambda: pick_github_asset("ViaVersion/ViaBackwards", r"ViaBackwards-[\d.]+\.jar")),
        ("ViaRewind", lambda: pick_github_asset("ViaVersion/ViaRewind", r"ViaRewind-[\d.]+\.jar")),
        ("TAB", lambda: pick_github_asset("NEZNAMY/TAB", r"TAB\.v[\d.]+\.jar", exclude=r"Paper\.1\.20\.5")),
        ("DeluxeMenus", lambda: pick_hangar_jar("DeluxeMenus")),
        ("Citizens2", pick_citizens2_1_21_11),
        ("CMILib", lambda: pick_github_asset("Zrips/CMILib", r"CMILib[\d.]+\.jar")),
        ("Jobs", lambda: pick_github_asset("Zrips/Jobs", r"Jobs[\d.]+\.jar")),
        ("QuickShop-Hikari", lambda: pick_github_asset("QuickShop-Community/QuickShop-Hikari", r"QuickShop-Hikari-[\d.]+\.jar")),
        ("CrazyAuctions", lambda: pick_github_asset("Crazy-Crew/CrazyAuctions", r"CrazyAuctions-.*\.jar")),
        ("ScreamingBedWars", lambda: pick_modrinth_jar("screamingbedwars")),
        ("RealSkywars", lambda: pick_modrinth_jar("realskywars")),
        ("Duels-Optimised", lambda: pick_modrinth_jar("duels-optimised")),
        ("OldCombatMechanics", lambda: pick_github_asset("kernitus/BukkitOldCombatMechanics", r"OldCombatMechanics\.jar")),
        ("MagicSpells", lambda: pick_github_tag_asset("TheComputerGeek2/MagicSpells", "4.0-Beta-18", r"MagicSpells-.*\.jar")),
        ("Bending", lambda: pick_github_tag_asset("PrimordialMoros/Bending", "v3.15.0", r"bending-paper-.*\.jar")),
        ("MysticHorror", lambda: pick_modrinth_jar("mystichorror")),
        ("Herobrine", lambda: pick_github_tag_asset("euandrelucas/herobrine", "v1.0.0-b5dabea", r"Herobrine-.*\.jar")),
    ]

    if not args.no_temp:
        tasks.append(("Chunky (temp)", lambda: pick_modrinth_jar("chunky")))
    # FAWE is required at runtime by RealSkywars (depend: [WorldEdit])
    tasks.append(("FastAsyncWorldEdit", lambda: pick_github_asset("IntellectualSites/FastAsyncWorldEdit", r"FastAsyncWorldEdit-Paper-[\d.]+\.jar")))

    for label, resolver in tasks:
        try:
            print(f"[GET ] {label}...")
            filename, url = resolver()
            # Keep LuckPerms real versioned filename if URL contains it
            if label == "LuckPerms" and url.rsplit("/", 1)[-1].endswith(".jar"):
                filename = url.rsplit("/", 1)[-1]
            dest = plugins_dir / filename
            download_file(url, dest)
            print(f"  OK   {filename}")
        except Exception as exc:
            if label == "DeluxeMenus":
                try:
                    fname, furl = pick_modrinth_jar("deluxemenus")
                    download_file(furl, plugins_dir / fname)
                    print(f"  OK   {fname} (Modrinth fallback)")
                    continue
                except Exception:
                    pass
            if label == "CrazyAuctions":
                try:
                    fname, furl = pick_modrinth_jar("crazyauctions")
                    download_file(furl, plugins_dir / fname)
                    print(f"  OK   {fname} (Modrinth fallback)")
                    continue
                except Exception:
                    pass
            report_failure(f"{label}: {exc}")

    download_papi_expansions(plugins_dir / "PlaceholderAPI" / "expansions", report_failure)

    print("\n" + "=" * 70)
    print(f"Finished into: {plugins_dir}")
    print("All official plugins resolved automatically — zero manual SpigotMC downloads needed!")
    if not shutil.which("mvn"):
        print("\nNOTE: Maven ('mvn') was not found on PATH, so custom plugins were skipped:")
        print("  - CyberElementalSMP-1.0.0.jar")
        print("  - CyberGodSMP-1.0.0.jar")
        print("  - CyberUnstableSMP-1.0.0.jar")
        print("  - CyberHorrorSMP-1.0.0.jar")
        print("  - CyberBootstrap-1.0.0.jar")
        print("  Download the ready-to-upload zip from GitHub Actions ('Build CyberCraft Zampto Bundle')")
        print("  or compile all five in plugins-src/ with JDK 21 + Maven.")
    print("=" * 70)

    if failures:
        print("\nSome downloads failed:", file=sys.stderr)
        for item in failures:
            print(f"  - {item}", file=sys.stderr)
        return 0 if args.allow_partial else 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
