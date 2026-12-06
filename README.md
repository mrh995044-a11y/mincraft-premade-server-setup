# CyberCraft — Zero-Lag Pre-Made Minecraft Server

A complete, pre-configured **multi-gamemode Minecraft network in a single JVM**,
built for **8 GB RAM and 2 vCores (200% CPU)**. Modelled on Mineberry-style
networks: one server, many worlds, every config pre-tuned.

> **Target:** Purpur **1.21.11** · Java 21 · `-Xms6500M -Xmx6500M` · Aikar's Flags
> **Clients supported:** 1.8.x → 1.21.x (cracked **and** premium accounts)

---

## What you get

| Deliverable | Where |
|---|---|
| **1. RAM allocation plan + startup command** | [`docs/01-RAM-AND-STARTUP.md`](docs/01-RAM-AND-STARTUP.md) · [`server/start.sh`](server/start.sh) · [`server/start.bat`](server/start.bat) · [`server/start-safe.sh`](server/start-safe.sh) |
| **2. Lightweight plugin list (35+ jars)** | [`docs/02-PLUGIN-LIST.md`](docs/02-PLUGIN-LIST.md) — includes *CyberBootstrap* auto-setup, zero-auth direct lobby spawn, + *deliberately not installed* table |
| **3. Optimisation configs** | [`server/server.properties`](server/server.properties) · [`bukkit.yml`](server/bukkit.yml) · [`spigot.yml`](server/spigot.yml) · [`config/paper-world-defaults.yml`](server/config/paper-world-defaults.yml) · [`config/paper-global.yml`](server/config/paper-global.yml) · [`purpur.yml`](server/purpur.yml) — reasoning in [`docs/04-PERFORMANCE-TUNING.md`](docs/04-PERFORMANCE-TUNING.md) |
| **4. Ready-to-use YAML** — DeluxeMenus, TAB, LuckPerms | [`server/plugins/DeluxeMenus/`](server/plugins/DeluxeMenus) · [`server/plugins/TAB/`](server/plugins/TAB) · [`server/plugins/LuckPerms/`](server/plugins/LuckPerms) · [`setup/luckperms-setup.txt`](setup/luckperms-setup.txt) · branding in [`docs/05-RANKS-AND-BRANDING.md`](docs/05-RANKS-AND-BRANDING.md) |
| **5. World layout + install guide** | [`docs/03-WORLD-LAYOUT.md`](docs/03-WORLD-LAYOUT.md) · [`docs/06-INSTALL-GUIDE.md`](docs/06-INSTALL-GUIDE.md) |
| **1.21 PvP Modes** — Mace, Spear & Elytra (FFA + 1v1 Duels, custom arenas & kits) | [`docs/09-PVP-MODES.md`](docs/09-PVP-MODES.md) · [`setup/arena-builds/`](setup/arena-builds) · [`setup/pvp-modes-setup.txt`](setup/pvp-modes-setup.txt) |
| **Elemental SMP** — 8 Elements + 3D Display Skills, Ascension Power `0–5` & Fusion (`/element fusion`, `/ecast`), Elemental Titan & Abyssal Leviathan, Forge Mythic Weapons, plus isolated `Bending` (`/b`) & `MagicSpells` (`/cast`) | [`docs/10-ELEMENTAL-SMP.md`](docs/10-ELEMENTAL-SMP.md) · [`plugins-src/CyberElementalSMP/`](plugins-src/CyberElementalSMP) · [`setup/elemental-smp-setup.txt`](setup/elemental-smp-setup.txt) |
| **Hand of God, Unstable & Horror SMP** — 9 Divine Powers w/ JOML 3D Display VFX (`CyberGodSMP`), 4 Custom Realms & 3D Orbital Rods (`CyberUnstableSMP`), and Horror SMP (`CyberHorrorSMP` + isolated `MysticHorror` & `Herobrine`: Perpetual-Night Pale Oak Garden, Sanctuary Creakings, Sanity BossBar, Blood Moons, 3D Shadow Stalkers, Cursed Relics) | [`plugins-src/CyberGodSMP/`](plugins-src/CyberGodSMP) · [`plugins-src/CyberUnstableSMP/`](plugins-src/CyberUnstableSMP) · [`plugins-src/CyberHorrorSMP/`](plugins-src/CyberHorrorSMP) |
| **Custom HD Resource Pack (Zero Client Mods)** — 42 custom 8-frame animated 32x32 textures + sculpted 3D models incl. Horror Relics, dynamic Stormcaller Bow pull & Orbital Rod cast states (`1.21.4–1.21.11`) + `/cyberpack` HTTP/URL push | [`tools/build-resource-pack.py`](tools/build-resource-pack.py) · [`server/resource-pack/`](server/resource-pack) |
| **Turnkey Zampto.net Hosting & Plugin Downloader** — 100% auto-downloader, CI ZIP bundle, `CyberBootstrap` first-boot automation, port & 10 GB disk tips | [`docs/11-ZAMPTO-HOSTING-GUIDE.md`](docs/11-ZAMPTO-HOSTING-GUIDE.md) · [`plugins-src/CyberBootstrap/`](plugins-src/CyberBootstrap) · [`setup/download-plugins.sh`](setup/download-plugins.sh) · [`setup/download-plugins.ps1`](setup/download-plugins.ps1) |
| **Bonus** — troubleshooting, version matrix, validator, backup, systemd unit | [`docs/07`](docs/07-TROUBLESHOOTING.md) · [`docs/08`](docs/08-VERSIONS-AND-COMPATIBILITY.md) · [`setup/`](setup) · [`tools/validate-configs.py`](tools/validate-configs.py) |

---

## The 60-second version

```bash
# 1. Lay out the server and fetch Purpur
./setup/install.sh /opt/cybercraft

# 2. Download ALL official plugins + compile CyberElementalSMP & CyberBootstrap
./setup/download-plugins.sh /opt/cybercraft --skip-purpur

# 3. Pre-place the per-world Paper configs into the world folders
./setup/apply-per-world-configs.sh /opt/cybercraft

# 4. Boot! CyberBootstrap automatically configures worlds, Lobby Hub, arenas,
#    8 LuckPerms ranks, MV-Inventories, PAPI expansions, NPCs & Duels on boot #1!
cd /opt/cybercraft && ./start.sh

# 5. (Optional) Add custom BedWars/SkyWars islands (setup/minigames-setup.txt)
#    and pre-generate chunks with nobody online, then uninstall Chunky
cat setup/pregenerate.sh

# 6. Backups
crontab -e    #  0 */6 * * * /opt/cybercraft/backup.sh >> ...
```

Full walkthrough with a 15-point final checklist:
[`docs/06-INSTALL-GUIDE.md`](docs/06-INSTALL-GUIDE.md).

---

## Architecture at a glance

```
Single Purpur JVM — 6.5 GB heap — 2 vCores
│
├── world                    Cyber-Lobby       biophilic-cyberpunk hub, join hotbar, portals, NPCs, /menu
├── cyber_survival           Cyber-Survival    SMP: claims, shops, auctions, jobs
├── cyber_survival_nether    Survival Nether
├── cyber_survival_the_end   Survival End
├── elemental_smp            Elemental SMP     SMP + 8 Elements, Titan boss, Forge weapons, clans & events
├── elemental_smp_nether     Elemental Nether
├── elemental_smp_the_end    Elemental End
├── god_smp                  Hand of God SMP   9 Divine Powers unlocked with 30 XP levels (/god)
├── god_smp_nether           God SMP Nether
├── god_smp_the_end          God SMP End
├── horror_smp               Horror SMP        Perpetual-Night Pale Oak Garden, Creakings, Herobrine, Sanity BossBar, Blood Moons & Cursed Relics (/horror)
├── horror_smp_nether        Horror SMP Nether
├── horror_smp_the_end       Horror SMP End
├── unstable_smp             Unstable SMP      Shattered Overworld + Orbital Strike Rods (/unstable)
├── unstable_great_sea       Great Sea         Custom ocean island realm
├── unstable_farlands        Far Lands         Custom corrupted plateau realm
├── unstable_underworld      Underworld        Custom basalt & obsidian cavern realm
├── bedwars_arena1           BEDWARS           void, all arenas in one world
├── skywars_arena1           SKYWARS           void
├── duels_arena1             DUELS (1.8)       void
├── pvp_mace                 CYBER-MACE        void, NEON COLOSSEUM (FFA + 1v1)
├── pvp_spear                CYBER-SPEAR       void, ABYSSAL TRENCH (FFA + 1v1)
└── pvp_elytra               CYBER-ELYTRA      void, SKYFORGE (FFA + 1v1)
```

**No BungeeCord, no Velocity.** Five backend JVMs on 2 cores would give you
*less* usable heap than one 6.5 GB JVM, plus five competing garbage collectors.
Empty arena worlds cost nothing (`disable-world-ticking-when-empty: true`).
Full argument: [`docs/03-WORLD-LAYOUT.md` §1](docs/03-WORLD-LAYOUT.md).

---

## The five settings that do most of the work

| Setting | File | Value | Effect |
|---|---|---|---|
| `spawn-limits.monsters` | `bukkit.yml` | `20` (vanilla 70) | −71 % hostile mob AI — the most expensive per-entity work |
| `entity-activation-range` | `spigot.yml` | `monsters: 24`, `misc: 8` | Entities outside these ranges run **no AI at all** |
| `max-entity-collisions` | `paper-world-defaults.yml` | `2` (vanilla 8) | Skips ~75 % of the per-tick entity-pair collision checks |
| `inactive-mob-goal-selector-throttle-rate` | `paper-world-defaults.yml` | `8` (vanilla: every tick) | Far-away mobs do ⅛ of their AI work |
| `tps-catchup` | `purpur.yml` | `false` | Kills the catch-up death spiral |

Plus `view-distance=6` / `simulation-distance=4`, `redstone-implementation:
ALTERNATE_CURRENT`, and Aikar's Flags with `InitiatingHeapOccupancyPercent=15`.
Every value is explained in [`docs/04-PERFORMANCE-TUNING.md`](docs/04-PERFORMANCE-TUNING.md).

---

## Ranks

| Group | Weight | Tag | Inherits |
|---|---:|---|---|
| `owner` | 100 | `&4&lOWNER` | `admin` |
| `admin` | 60 | `&c&lADMIN` | `mod` |
| `mod` | 50 | `&6&lMOD` | `helper` |
| `helper` | 40 | `&e&lHELPER` | `overlord` |
| `overlord` | 30 | `&d&lOVERLORD` | `neon` |
| `neon` | 20 | `&b&lNEON` | `cyber` |
| `cyber` | 10 | `&a&lCYBER` | `default` |
| `default` | 1 | `&7Member` | — |

Staff inherit the top paid tier. World-specific permissions use **LuckPerms
world contexts** (`world=<name>`) instead of the PerWorldPlugins jar.
[`setup/luckperms-setup.txt`](setup/luckperms-setup.txt) creates everything in
one paste.

---

## Branding

`&b&lCYBER&d&lCRAFT` appears in chat (EssentialsChat + PlaceholderAPI), the
MOTD, the TAB sidebar and header/footer, every DeluxeMenus GUI, kick messages,
GriefPrevention messages and WorldGuard deny-messages.

Three colour dialects are in play — **mixing them up is the #1 cause of
"my colours show as literal `&b`"**:

| Dialect | Use in |
|---|---|
| `&b&l` (legacy) | EssentialsChat, GriefPrevention, DeluxeMenus, WorldGuard, TAB, most plugins |
| `\u00A7b\u00A7l` (native §) | `server.properties`, `spigot.yml`, `bukkit.yml` |
| `<gradient:#00FFFF:#FF00FF>` (MiniMessage) | TAB v5, Purpur bossbars |

Details: [`docs/05-RANKS-AND-BRANDING.md` §5](docs/05-RANKS-AND-BRANDING.md).

---

## Repository layout

```
├── server/                       ← drop this whole folder's contents into your server root
│   ├── start.sh / start.bat / start-safe.sh
│   ├── server.properties
│   ├── bukkit.yml
│   ├── spigot.yml
│   ├── purpur.yml
│   ├── commands.yml
│   ├── eula.txt                  (pre-accepted, so the server boots first run)
│   ├── config/
│   │   ├── paper-global.yml
│   │   └── paper-world-defaults.yml
│   ├── per-world/<world>/paper-world.yml      ← applied by setup/apply-per-world-configs.sh
│   └── plugins/
│       ├── LuckPerms/config.yml
│       ├── TAB/                  (config, groups, animations, users, messages)
│       ├── DeluxeMenus/          (config + 4 gui_menus)
│       ├── Essentials/           (config, kits, motd, rules)
│       ├── EssentialsChat/config.yml          ← the chat format
│       ├── PlaceholderAPI/config.yml
│       ├── Multiverse-Core/config.yml
│       ├── WorldGuard/config.yml
│       ├── GriefPreventionData/config.yml
│       ├── Jobs/config.yml
│       ├── Citizens/config.yml
│       ├── OldCombatMechanics/config.yml
│       ├── Chunky/config.yml
│       ├── ViaVersion/ ViaBackwards/ ViaRewind/ config.yml
│       ├── Bending/bending.conf · MagicSpells/*.yml
│       └── Cyber*/config.yml · MysticHorror/config.yml
│
├── setup/                        ← console command scripts & shell helpers
│   ├── install.sh                        lay out a server directory
│   ├── download-plugins.sh / .ps1        fetch Purpur + official plugin jars
│   ├── worlds-setup.txt                  create the 23 worlds
│   ├── elemental-smp-setup.txt           Elemental SMP setup & MV-Inv isolation
│   ├── pvp-modes-setup.txt               Mace, Spear & Elytra (FFA + 1v1 Duels)
│   ├── arena-builds/                     vanilla /fill builds for all 3 PvP worlds
│   ├── luckperms-setup.txt               8 ranks + ~180 permissions
│   ├── placeholderapi-setup.txt
│   ├── worldguard-setup.txt
│   ├── lobby-npcs.txt
│   ├── minigames-setup.txt               arena checklist
│   ├── apply-per-world-configs.sh
│   ├── pregenerate.sh                    prints the Chunky commands
│   ├── backup.sh                         ionice'd, hard-link incremental
│   └── cybercraft.service                hardened systemd unit
│
├── plugins-src/                  ← Maven sources: CyberElementalSMP, CyberGodSMP, CyberUnstableSMP, CyberHorrorSMP, CyberBootstrap
├── docs/                         ← 01 … 11
└── tools/validate-configs.py     ← lints every YAML in the repo
```

---

## Verify the configs

```bash
python3 tools/validate-configs.py
```

Parses every YAML file in `server/` and `setup/`, reports syntax errors,
duplicate keys, tabs, and non-UTF8 bytes. Used as the repo's own CI check.

---

## Honest limits

- **2 vCores caps you at roughly 40 concurrent players** across all gamemodes.
  `max-players` is set to 40 in `server.properties`. Raise it only after
  `/spark tps` shows 20.0 at peak.
- **6.5 GB on an 8 GB box is tight.** The budget works out to ~7.4 GB of JVM
  with ~800 MB left for the OS and page cache. If you also run a database or a
  panel on the same machine, use `start-safe.sh` (6 GB). `docs/01` §3.
- **Anti-Xray costs CPU.** It is enabled in the survival world only, at
  `engine-mode: 1`. Turn it off there if TPS ever dips below 19.5.
- **1.8 support is the most expensive client path.** If your 1.8 population is
  small, removing ViaRewind deletes an entire translation layer. `docs/08` §4.
- **Arena setup is positional** and cannot be fully automated.
  `setup/minigames-setup.txt` is a checklist, not a paste-in script.
- **Plugin configs marked `PARTIAL OVERRIDE`** are merged with each plugin's own
  defaults on first boot. Multiverse-Core and Multiverse-Inventories ship no
  `config.yml` at all — they regenerate theirs from code, so they are
  configured with commands (`setup/worlds-setup.txt`) instead.

---

## Documentation index

| # | Document |
|---|---|
| 01 | [RAM Allocation Plan & Startup Command](docs/01-RAM-AND-STARTUP.md) |
| 02 | [Plugin List](docs/02-PLUGIN-LIST.md) |
| 03 | [World Layout & Architecture](docs/03-WORLD-LAYOUT.md) |
| 04 | [Aggressive Anti-Lag & CPU/RAM Optimisation](docs/04-PERFORMANCE-TUNING.md) |
| 05 | [Ranks & CyberCraft Branding](docs/05-RANKS-AND-BRANDING.md) |
| 06 | [Install Guide](docs/06-INSTALL-GUIDE.md) |
| 07 | [Troubleshooting](docs/07-TROUBLESHOOTING.md) |
| 08 | [Versions & Compatibility](docs/08-VERSIONS-AND-COMPATIBILITY.md) |

---

## Licence & attribution

Configuration files and documentation in this repository are provided as-is
for use with your own Minecraft server. Minecraft is a trademark of Mojang
Synergies AB; this project is not affiliated with or endorsed by Mojang.
Purpur, Paper and every plugin named here belong to their respective authors —
**download them from their official pages only** (see the warning at the top of
[`docs/02-PLUGIN-LIST.md`](docs/02-PLUGIN-LIST.md)).
