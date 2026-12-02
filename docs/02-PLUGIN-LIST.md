# 02 — Plugin List (27 permanent plugin jars + Chunky, all lightweight)

Every jar below earns its place. The list is deliberately short: **on 2 vCores
the plugin count itself is a performance characteristic**, because every
plugin registers event listeners and every listener runs on the main thread
for every matching event.

**Budget used:** 27 permanent plugin jars (plus temporary Chunky) + Purpur → roughly
600–800 MB of heap and a handful of listener chains. This is comfortably inside
the 6.5 GB heap.

> **Automated official downloader & Zampto bundle.** Run `./setup/download-plugins.sh`
> (Linux/macOS) or `.\setup\download-plugins.ps1` (Windows), or download the ready-to-upload
> artifact from **GitHub → Actions → Build CyberCraft Zampto Bundle** to get Purpur 1.21.11,
> all 25 external official plugin jars (pinned to verified 1.21.11-compatible builds such as
> Citizens2 `#4250`), plus both compiled custom jars (`CyberElementalSMP-1.0.0.jar` and
> `CyberBootstrap-1.0.0.jar`). Never grab jars from third-party "plugin packs" or rehosts:
> CyberCraft runs in offline mode, so an untrusted jar is a full server takeover.

---

## Tier 1 — Core (required, do not substitute)

| # | Plugin | Version | Job | Weight |
|---|---|---|---|---|
| 1 | **Purpur** | 1.21.11 | Server jar. Paper + hundreds of extra gameplay/performance knobs. | — |
| 2 | **LuckPerms** | 5.4.x | Permissions, ranks, **world contexts**, prefixes. | ~25 MB |
| 3 | **Vault** | 1.7.x | Economy/chat/permission abstraction API. No features of its own. | ~1 MB |
| 4 | **EssentialsX** | 2.20.x | Homes, warps, kits, TPA, AFK, economy backend, `/help`. | ~40 MB |
| 5 | **EssentialsX Chat** | *bundled with #4* | The chat **format** — this is where `&b&lCYBER&d&lCRAFT` lives. | ~2 MB |
| 6 | **PlaceholderAPI** | 2.11.x | Placeholder registry for TAB / DeluxeMenus / scoreboard. | ~8 MB |

**Why LuckPerms and not GroupManager / PermissionsEx:** GroupManager is
unmaintained and has no world contexts. PermissionsEx is abandoned. LuckPerms
is actively maintained, caches everything in memory (permission checks are a
HashMap hit, not a disk read), and its world contexts replace an entire plugin
(`PerWorldPlugins`) — see below.

---

## Tier 2 — Multi-world & protection

| # | Plugin | Version | Job | Weight |
|---|---|---|---|---|
| 7 | **Multiverse-Core** | 5.x | Creates and manages the 13 worlds. | ~15 MB |
| 8 | **Multiverse-Inventories** | 5.x | Per-world inventory/XP/health separation. | ~8 MB |
| 9 | **WorldGuard** | 7.0.x | Lobby + spawn + arena-boundary regions. | ~30 MB |
| 10 | **GriefPrevention** | 16.x | Player land claims in Cyber-Survival. | ~10 MB |

**Why GriefPrevention *and* WorldGuard** rather than one of them:

- GriefPrevention uses a **flat per-chunk array** for claims → O(1) lookup.
  It is the cheapest possible way to do player land claiming.
- WorldGuard uses a region index with priorities and flags → more expensive
  per lookup, but it is the only thing that can express "this area is
  invincible, no mob spawning, deny exit, custom deny-message".
- Using WorldGuard for player claims would put a region lookup on **every**
  block break, block place, and player move in survival. On 2 vCores that is
  measurable. Using GriefPrevention for the lobby would lose the flags.
- So: **WorldGuard = 4 hand-made regions. GriefPrevention = every player claim.**
  Best of both, and neither does work it is bad at.

**`use-player-move-event: false`** in `WorldGuard/config.yml` is the single
most important WorldGuard setting on this hardware — see
`docs/04-PERFORMANCE-TUNING.md`.

---

## Tier 3 — Cross-version & authentication

| # | Plugin | Version | Job | Weight |
|---|---|---|---|---|
| 11 | **ViaVersion** | 5.x | Lets **newer** clients join. | ~12 MB |
| 12 | **ViaBackwards** | 5.x | Lets **older** (1.9–1.20) clients join. | ~14 MB |
| 13 | **ViaRewind** | 3.x | Lets **1.7/1.8** clients join. | ~4 MB |
| 14 | **AuthMeReloaded** | 5.6.x | Registration + login for cracked players. | ~20 MB |
| 15 | **FastLogin** | 1.21.x | Auto-login/auto-register for **premium** players. | ~2 MB |

**The 1.8 → 1.21+ chain:** `ViaVersion → ViaBackwards → ViaRewind`, installed
in that order. All three must be present or the chain breaks.

**How cracked + premium works together:**

```
player connects
   │
   ├─ online-mode = false        (server.properties)
   │
   ├─ FastLogin asks Mojang: "is this name a paid account?"
   │        │
   │        ├─ YES → FastLogin auto-registers the player in AuthMe with an
   │        │        unguessable password and logs them in instantly.
   │        │        Their premium UUID is used → skin and identity preserved.
   │        │
   │        └─ NO  → AuthMe shows the normal /login or /register prompt.
   │
   └─ Either way the player ends up authenticated before they can chat or move.
```

> ⚠️ **AuthMe + FastLogin must be installed before you open the port.** With
> `online-mode=false` and no AuthMe, anyone can log in as anyone — including as
> your Owner account. CyberCraft's `AuthMe/config.yml` disables chat and
> movement until login for exactly this reason.

**Why not add `LibsDisguises`, `Geyser`, `Floodgate`?** Geyser/Floodgate (Bedrock
support) adds a whole second protocol translation layer on top of three Via
layers. On 2 vCores that is a bridge too far. Add it only after you have
measured your TPS with the Via chain alone.

---

## Tier 4 — Lobby & UX

| # | Plugin | Version | Job | Weight |
|---|---|---|---|---|
| 16 | **TAB** | 5.x | Tab list, sidebar scoreboard, header/footer, nametags, sorting. | ~18 MB |
| 17 | **DeluxeMenus** | 1.14.x | Game selector, rank shop, profile, server info GUIs. | ~6 MB |
| 18 | **Citizens** | 2.0.x | The NPC "portals" in the lobby. | ~12 MB |

**Why TAB (NEZNAMY) and not another TAB plugin:** it is the only one that
batches its per-player updates through a single scheduler and supports
`placeholder-refresh-intervals` per placeholder. That per-placeholder interval
control is what lets CyberCraft run a live scoreboard on a 2-core box without
it becoming a per-tick cost. See `server/plugins/TAB/config.yml`.

**Why no dedicated hub plugin (DeluxeHub / HubBasics):** everything a hub
plugin does is already covered here —
- *NPC portals* → Citizens
- *server selector* → DeluxeMenus
- *scoreboard / tab* → TAB
- *launchpads* → **vanilla slime blocks** (see below)
- *join/quit messages* → EssentialsX `motd.txt` / `config.yml`

That is one fewer plugin, one fewer listener set, and one fewer thing to break.

### Launchpads without a plugin

A **slime block** is a launchpad. That is vanilla behaviour: any entity landing
on one is bounced upward. Zero plugins, zero tick cost, zero configuration.

For a *directional* launchpad (the classic "slime block + trapdoor" parkour
boost), use **one** repeating command block:

```
execute as @a[x=100,y=65,z=200,dx=1,dy=1,dz=1] run tp @s ~ ~5 ~ facing 0 0
```

That selector scans at most 40 players 20×/second — negligible — and only runs
while a player is standing on that exact block. `enable-command-block=true` is
already set in `server.properties`, and `command-blocks.permissions-level: 2`
in `paper-world-defaults.yml` keeps them from running op-only commands.

If you want more than two or three launchpads, **then** add a tiny dedicated
plugin (e.g. `HubBasics`) rather than twenty command blocks.

---

## Tier 5 — Survival economy

| # | Plugin | Version | Job | Weight |
|---|---|---|---|---|
| 19 | **Jobs Reborn** | 5.x | The economy engine — paid work. | ~35 MB |
| 20 | **QuickShop-Hikari** | 6.x | Player chest shops. | ~15 MB |
| 21 | **CrazyAuctions** | 1.7.x | Open-source (MIT) server-wide auction house (`/ah`). | ~10 MB |

**Why QuickShop-Hikari and not QuickShop / ShopGUI+:** Hikari's fork is the
actively maintained one, uses HikariCP-style batched database writes, and does
not do a per-tick shop scan.

**Why no separate economy plugin (CMI, Craftconomy, EconomyPlus):**
EssentialsX already ships a Vault-compatible economy. Adding a second economy
means two balance ledgers that can disagree, plus a database to run. One source
of truth.

> **Jobs Reborn is the heaviest plugin in this stack.** It listens to almost
> every Bukkit event. The four rules that keep it affordable — fewer jobs, no
> pay-for-everything jobs, `EconomyAsync: true`, no payout broadcasting — are
> documented at the top of `server/plugins/Jobs/config.yml`. Read them before
> you add a 30th job.

---

## Tier 6 — Minigames

| # | Plugin | Version | Job | Weight |
|---|---|---|---|---|
| 22 | **BedWars2023** *(1.21.11 fork of BedWars1058)* | 5.x | BedWars arenas, shop, stats, auto-reset (`v1_21_r7` native support). | ~20 MB |
| 23 | **RealSkywars** | 1.3.x | Open-source (MIT) SkyWars (`/sw`, `/rsw`), kits, cages, auto-reset. | ~14 MB |
| 24 | **Duels Optimised** | 4.x | 1v1 arenas: Nodebuff / Sumo / Boxing / Build UHC + 1.21 Mace/Spear/Elytra. | ~10 MB |

**BedWars1058 vs ScreamingBedWars — why 1058 wins on 2 vCores:**

| | BedWars1058 | ScreamingBedWars |
|---|---|---|
| World model | **All arenas in one world** (arena groups are sub-regions) | **One world per arena** |
| Chunk cache | Shared across every arena | One per arena → N× the memory |
| Per-world tick loops | 1 | N |
| Extras bundled | Shop, stats, holograms, leaderboard signs | Separate addons for most |
| Active maintenance | Yes | Yes |

On an 8 GB box, one world instead of ten is the whole argument. Every extra
world is another `ServerLevel`, another chunk cache, another set of region-file
handles, and another entry in the tick loop.

For **Purpur 1.21.11**, CyberCraft uses **BedWars2023** (`tomkeuper/BedWars2023`,
which includes `versionsupport_v1_21_r7`), **RealSkywars** (`joserodpt/RealSkywars`
on Modrinth, MIT), **CrazyAuctions** (`Crazy-Crew/CrazyAuctions`, MIT), and
**Duels Optimised** (`dumbo-the-developer` on Modrinth) — all open-source, API-downloadable,
and compatible with 1.21.11 natively.

Plus **CyberBootstrap** (`plugins-src/CyberBootstrap/`) automates first-boot setup
once (`state.yml` `completed: true` after run #1) — building the Cyber-Lobby, creating
all 12 extra worlds, building the 3 custom 1.21 arenas + 1.8 Duel Colosseum, applying
LuckPerms ranks, MV-Inventories isolation, PlaceholderAPI expansions, Citizens NPCs,
and seeding 7 Duels kits/arenas/queues automatically.

**Why Duels instead of a full Practice/Queue plugin:** Duels is one jar that
already implements the four kits you asked for plus queues, signs, stats and
arena reuse. A full practice plugin (e.g. PracticePro-style) is 3–4× the jar
size and does per-tick scoreboard work you do not need.

---

## Tier 7 — Combat & custom CyberCraft features

| # | Plugin | Version | Job | Weight |
|---|---|---|---|---|
| 25 | **OldCombatMechanics** | 1.20.x | Restores 1.8 combat in BedWars/SkyWars/Duels arenas only. | ~4 MB |
| 26 | **CyberElementalSMP** *(custom)* | 1.0.0 | Custom Fire/Water/Earth/Wind/Lightning Elemental SMP abilities + HUD. | ~1 MB |
| 27 | **CyberBootstrap** *(custom)* | 1.0.0 | Zero-touch first-boot hub/arena/worlds/NPCs/LuckPerms/Duels setup (`state.yml`). | ~1 MB |

OCM is enabled **only in the 1.8 arena worlds** (`bedwars_arena1`, `skywars_arena1`,
`duels_arena1` in `server/plugins/OldCombatMechanics/config.yml → worlds:`).
The three 1.21 PvP worlds (`pvp_mace`, `pvp_spear`, `pvp_elytra`) and `elemental_smp*` stay excluded so
Mace smashes, Wind Burst, Trident Riptide, and Elytra offhand mechanics work. Survival keeps modern combat, because the attack cooldown is part
of the 1.9+ survival balance and running OCM there costs a listener invocation
on every hit for no benefit.

---

## Tier 8 — Tooling & WorldEdit

| Plugin | Job | **Remove after use** |
|---|---|---|
| **Chunky** | Pre-generates every world out to its border. | ✅ Yes |
| **FAWE** (FastAsyncWorldEdit) | Async WorldEdit backend (required by **RealSkywars** + arena pasting). | ❌ Keep (required by RealSkywars) |

Chunky is purely a maintenance tool: once pre-generation completes, removing
Chunky leaves zero extra chunk/task listeners active. `setup/pregenerate.sh`
ends with the Chunky uninstall step. **Keep FAWE installed**, because
`RealSkywars` declares `depend: [WorldEdit]` in its `plugin.yml`.

---

## Deliberately NOT installed

| Plugin | Why it is excluded |
|---|---|
| **BungeeCord / Velocity** | Single-server architecture. A proxy means 2+ JVMs competing for 2 cores and 8 GB. See `docs/03-WORLD-LAYOUT.md`. |
| **PerWorldPlugins** | Replaced by **LuckPerms world contexts** (`world=<name>`). No extra plugin, no extra listener, and it is evaluated inside LuckPerms' cached context calculator. |
| **ClearLag / Clearlagg** | Its job (periodic entity/item purge) causes a **full world scan on the main thread** — the exact lag spike it exists to prevent. Replaced by Paper's native `alt-item-despawn-rate`, `despawn-ranges`, `merge-radius`, `item-despawn-rate`, `arrow-despawn-rate`, and `max-entity-collisions`. See `docs/04-PERFORMANCE-TUNING.md`. |
| **Multiverse-Portals** | Replaced by Citizens NPCs with a `command` trait. One fewer plugin. |
| **NoCheatPlus / Matrix / Vulcan / AAC** | Full anticheats cost 5–15 % of tick time on 2 cores. CyberCraft uses Paper's built-in `anticheat.anti-xray` (survival only) + `moved-wrongly-threshold` / `moved-too-quickly-multiplier` in `spigot.yml` + `packet-limiter` in `paper-global.yml`. If you must add an anticheat, **GrimAC** is the only one written to be cheap — and measure before and after. |
| **ProtocolLib** | Not needed. TAB bundles PacketEvents; ViaVersion bundles its own packet handling. |
| **WorldEdit** (non-async) | Its large-region operations are synchronous and will freeze a 2-core server. Use **FAWE**, and only while building. |
| **CMI** | Enormous (40+ MB jar) and overlaps with 6 plugins already in this list. |
| **ShopGUI+** | Paid, heavy, and it replaces the player-driven chest-shop economy that CyberCraft's Jobs/QuickShop/CrazyAuctions loop is built around. |
| **LagAssist / Spark (plugin)** | LagAssist's "mob stacker" and "chunk limiter" fight Paper's own optimisations. Spark is **already built into Purpur** — just run `/spark profiler start`. |
| **LeaderHeads / ajLeaderboards** | Leaderboard holograms re-query the database on a timer for every player in range. Use TAB's `belowname` (off) or a static sign instead. |
| **DecentHolograms / HolographicDisplays** | Each hologram line is an armour-stand entity ticking forever. CyberCraft puts its branding in the TAB sidebar and DeluxeMenus titles instead. |
| **Geyser / Floodgate** | A fourth protocol translation layer. Add only after measuring the Via chain. |

---

## Install order

Order matters — several plugins depend on others being present at boot:

```
1. Vault                       (needed by EssentialsX, LuckPerms chat, TAB, QuickShop, CrazyAuctions, Jobs)
2. LuckPerms
3. PlaceholderAPI              (needed by TAB, DeluxeMenus)
4. EssentialsX + EssentialsX Chat
5. Multiverse-Core, Multiverse-Inventories
6. WorldGuard, GriefPrevention
7. ViaVersion, ViaBackwards, ViaRewind      (in that order)
8. AuthMeReloaded, FastLogin
9. TAB, DeluxeMenus, Citizens
10. Jobs Reborn, QuickShop-Hikari, CrazyAuctions
11. BedWars2023, RealSkywars, Duels Optimised
12. OldCombatMechanics, CyberElementalSMP, CyberBootstrap
13. FastAsyncWorldEdit (required by RealSkywars), Chunky (temporary)
```

Then follow `docs/06-INSTALL-GUIDE.md`.
