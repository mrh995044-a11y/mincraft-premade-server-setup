# 03 — World Layout & Architecture

## 1. Why one JVM, not a proxy network

The brief asks for a Mineberry-style multi-gamemode network on **8 GB RAM and
2 vCores**. The instinct is BungeeCord/Velocity. On this hardware that is the
wrong call, and it is worth being precise about why.

A Velocity network for CyberCraft would look like:

```
Velocity (proxy JVM, ~1 GB)
 ├── Lobby        (JVM, 1.5 GB)
 ├── Survival     (JVM, 3.0 GB)
 ├── BedWars      (JVM, 1.5 GB)
 ├── SkyWars      (JVM, 1.0 GB)
 └── Duels        (JVM, 1.0 GB)
                   ─────────
                   9.0 GB   ← does not fit in 8 GB
```

and that is *before* the ~1.2 GB of per-JVM overhead (metaspace + code cache +
GC structures + thread stacks) multiplied by five. Realistically you would have
to run each backend at 1.5–2 GB, giving you **less total usable heap than a
single 6.5 GB JVM**, plus:

- **Five GCs** competing for 2 cores. Five independent collection cycles on two
  cores means a GC pause on any backend can stall the others.
- **Five chunk caches.** The survival world's spawn chunks are cached in the
  survival JVM only; there is no sharing.
- **Five sets of plugin instances.** Every plugin loads five times.
- **Proxy hop latency** on every gamemode switch, plus a full re-handshake.
- **Five JVMs' worth of thread stacks and netty pools.**

One JVM, many worlds:

```
Single Purpur JVM (6.5 GB heap)
 ├── world                    Cyber-Lobby      (void)
 ├── cyber_survival           Cyber-Survival   (normal)
 ├── cyber_survival_nether    Survival Nether
 ├── cyber_survival_the_end   Survival End
 ├── elemental_smp            Elemental SMP    (normal)
 ├── elemental_smp_nether     Elemental Nether
 ├── elemental_smp_the_end    Elemental End
 ├── bedwars_arena1           BedWars          (void)
 ├── skywars_arena1           SkyWars          (void)
 ├── duels_arena1             Duels (1.8)      (void)
 ├── pvp_mace                 Cyber-Mace       (void, FFA + 1v1)
 ├── pvp_spear                Cyber-Spear      (void, FFA + 1v1)
 └── pvp_elytra               Cyber-Elytra     (void, FFA + 1v1)
```

- **One heap, one GC.** No cross-JVM contention.
- **Shared chunk cache.** Chunks near spawn are loaded once.
- **One set of plugins.** Every plugin loads once, registers listeners once.
- **Zero-configuration cross-world teleport.** `/mv tp` is an in-process
  dimension change — no proxy, no re-handshake, no re-authentication.
- **Empty worlds cost (almost) nothing.** See §4.

The only thing a proxy buys you is horizontal scale — more machines. You do not
have more machines. You have two cores.

---

## 2. The thirteen worlds

| # | Folder | Display name | Type | Generator | Purpose |
|---|---|---|---|---|---|
| 1 | `world` | **Cyber-Lobby** | Overworld | **Empty flat / void** | Hub, NPCs, parkour, selector |
| 2 | `cyber_survival` | **Cyber-Survival** | Overworld | Normal (default) | SMP: claims, shops, jobs, auctions |
| 3 | `cyber_survival_nether` | Cyber-Survival (Nether) | Nether | Default | Nether for world #2 |
| 4 | `cyber_survival_the_end` | Cyber-Survival (End) | End | Default | End for world #2 |
| 5 | `bedwars_arena1` | **BEDWARS** | Overworld | **Void** | All BedWars arenas |
| 6 | `skywars_arena1` | **SKYWARS** | Overworld | **Void** | All SkyWars arenas |
| 7 | `duels_arena1` | **DUELS** | Overworld | **Void** | Classic 1.8 Duels arenas |
| 8 | `pvp_mace` | **CYBER-MACE** | Overworld | **Void** | NEON COLOSSEUM — 1.21 Mace FFA + 1v1 court |
| 9 | `pvp_spear` | **CYBER-SPEAR** | Overworld | **Void** | ABYSSAL TRENCH — 1.21 Trident FFA + 1v1 court |
| 10 | `pvp_elytra` | **CYBER-ELYTRA** | Overworld | **Void** | SKYFORGE — 1.21 Aerial Mace/Elytra FFA + 1v1 court |
| 11 | `elemental_smp` | **ELEMENTAL SMP** | Overworld | Normal (default) | Survival + Fire/Water/Earth/Air powers & Vault upgrades |
| 12 | `elemental_smp_nether` | Elemental SMP (Nether) | Nether | Default | Nether for world #11 |
| 13 | `elemental_smp_the_end` | Elemental SMP (End) | End | Default | End for world #11 |

### Why `world` is the lobby

The folder named by `level-name` in `server.properties` **must** exist and is
created by the server itself on first boot — Multiverse can only *import* it.
Rather than waste that world on a throwaway overworld, CyberCraft makes it the
lobby and generates it as a **true void world**:

```properties
level-type=minecraft\:flat
generator-settings={"layers": [], "biome": "minecraft:the_void"}
```

An empty layer list means the chunk generator produces literally nothing. No
terrain, no structures, no decoration, no mob spawning. There is no `VoidGen`
plugin to install and no generator overhead at runtime.

### Why the arenas are void worlds

Three separate arena worlds, all void:

- **Creation is instant.** Nothing to generate.
- **Disk footprint ≈ 0** until you paste arena schematics.
- **Nothing ticks.** Combined with
  `unsupported-settings.disable-world-ticking-when-empty: true` in
  `server/per-world/<arena>/paper-world.yml`, an arena world with no players in
  it performs **zero** chunk ticking and **zero** block-entity ticking.
- **One world per gamemode, not per arena.** BedWars2023 keeps every arena
  inside a single world as sub-regions, so all your BedWars arenas share one
  chunk cache. RealSkywars and Duels Optimised work the same way.

### Why separate Nether/End worlds

Because CyberCraft is multi-world, Multiverse can only manage worlds it knows
about. Creating `cyber_survival_nether` and `cyber_survival_the_end` as
first-class worlds means:

- Multiverse-Inventories can group them with `cyber_survival` so the
  **inventory is shared across all three** (you keep your pickaxe going to the
  Nether — the correct behaviour).
- Each gets its own `spigot.yml` view/simulation distance and its own
  `paper-world.yml` override.
- World borders can be set per dimension.

---

## 3. World creation

Everything is in **`setup/worlds-setup.txt`** — paste it into the console after
the first boot. Highlights:

```text
mv conf enforceaccess true          # only worlds you grant access to are joinable
mv conf prefixchat false            # EssentialsChat formats chat, not Multiverse
mv conf firstspawnoverride true
mv conf firstspawnworld world       # new players land in the Cyber-Lobby

mv import world normal --no-structures
mv create cyber_survival normal
mv create cyber_survival_nether nether
mv create cyber_survival_the_end end
mv create elemental_smp normal
mv create elemental_smp_nether nether
mv create elemental_smp_the_end end
mv create bedwars_arena1 normal -t FLAT --generator-settings '{"layers":[],"biome":"minecraft:the_void"}'
mv create skywars_arena1 normal -t FLAT --generator-settings '{"layers":[],"biome":"minecraft:the_void"}'
mv create duels_arena1   normal -t FLAT --generator-settings '{"layers":[],"biome":"minecraft:the_void"}'
mv create pvp_mace       normal -t FLAT --generator-settings '{"layers":[],"biome":"minecraft:the_void"}'
mv create pvp_spear      normal -t FLAT --generator-settings '{"layers":[],"biome":"minecraft:the_void"}'
mv create pvp_elytra     normal -t FLAT --generator-settings '{"layers":[],"biome":"minecraft:the_void"}'
```

> If `/mv create` rejects a flag, run `/mv create` alone — it prints the exact
> syntax for your Multiverse version. The flag names moved slightly between MV4
> and MV5; the *intent* of every line above is stable.

### World borders

| World | Radius (blocks) | Why |
|---|---:|---|
| `cyber_survival` | 5000 | 10,000 × 10,000. Large enough to never feel cramped, small enough to pre-generate (~98k chunks, ~4 GB on disk). |
| `cyber_survival_nether` | 2000 | Nether is 1:8 scale, so 2,000 blocks ≈ 16,000 overworld-equivalent. |
| `cyber_survival_the_end` | 2000 | The End's main island is ~1,000 blocks. |
| `world` (lobby) | 300 | The hub is ~100 blocks. 300 stops anyone flying out and generating void chunks. |
| `bedwars_arena1` | 300 | Arenas are ~120 blocks. |
| `skywars_arena1` | 300 | Islands are ~80 blocks. |
| `duels_arena1` | 300 | Duels arenas are ~40 blocks. |
| `pvp_mace` | 300 | Holds both FFA NEON COLOSSEUM `(0,64,0)` and 1v1 court `(200,64,0)`. |
| `pvp_spear` | 300 | Holds both FFA ABYSSAL TRENCH `(0,62,0)` and 1v1 court `(200,62,0)`. |
| `pvp_elytra` | 400 | Holds both FFA SKYFORGE `(0,64,0)` and 1v1 court `(240,64,0)` with wide glide room. |
| `elemental_smp` | 3500 | 7,000 × 7,000 SMP world (~48k chunks pre-generated). |
| `elemental_smp_nether` | 1500 | Nether for Elemental SMP. |
| `elemental_smp_the_end` | 1500 | End for Elemental SMP. |

Borders are **mandatory** on 8 GB. An unbounded world means an unbounded
region-file footprint and unbounded generation cost the moment a player flies
out. `Multiverse-Border` handles all seven in one command (`mvb set <world> <radius>`).

---

## 4. Inventory separation

Handled by **Multiverse-Inventories**, configured by grouping worlds:

```
Group "survival":  cyber_survival, cyber_survival_nether, cyber_survival_the_end
                   → shares inventory, armour, offhand, XP, ender chest
Group "lobby":     world
                   → its own inventory (the selector compass, etc.)
Group "bedwars":   bedwars_arena1  → own inventory
Group "skywars":   skywars_arena1  → own inventory
Group "duels":     duels_arena1    → own inventory
Group "mace_ffa":  pvp_mace        → own inventory (kit /kit mace)
Group "spear_ffa": pvp_spear       → own inventory (kit /kit spear)
Group "elytra_ffa":pvp_elytra      → own inventory (kit /kit elytra)
Group "elemental_smp": elemental_smp, elemental_smp_nether, elemental_smp_the_end
                   → shares inventory, armour, XP, ender chest (isolated from cyber_survival)
```

Configure it in-game with `/mvinv` (Multiverse-Inventories' own command set),
or by editing the `groups.yml` and per-world `config.yml` files it generates
under `plugins/Multiverse-Inventories/` after first boot. Multiverse-Inventories
regenerates its own config from code, so CyberCraft does not ship a
`config.yml` for it — edit the generated files, or use the in-game commands.

---

## 5. How players move between worlds

**No portals plugin.** Three mechanisms, all already in the stack:

| Mechanism | Used by | Command |
|---|---|---|
| **DeluxeMenus** game selector | `/menu`, `/servers`, `/play` | `[console] mv tp %player_name% <world>` |
| **Citizens NPCs** | The lobby's "portal" NPCs | `/npc command add mv tp %player% <world>` |
| **Minigame plugins** | BedWars/SkyWars/Duels join | Their own `/bw join`, `/sw`, `/queue` or `/duel` |

The selector and NPCs both use `[console] mv tp`, so **players need no
Multiverse permissions at all**. The command is a fixed string with a
`%player_name%` placeholder that DeluxeMenus/Citizens substitutes — there is no
injection path.

This is why `docs/02-PLUGIN-LIST.md` excludes Multiverse-Portals: the NPC
approach gives you talking, named, looking portals for one fewer plugin.

---

## 6. The Cyber-Lobby build

A compact cyberpunk void hub. Nothing here needs a plugin:

- **Spawn platform** — a floating neon build at `0, 64, 0`, protected by the
  `lobby_spawn` WorldGuard region (`setup/worldguard-setup.txt`).
- **4 NPC portals** on pedestals — BedWars, SkyWars, Duels, Cyber-Survival
  (`setup/lobby-npcs.txt`).
- **1 selector NPC** opening the DeluxeMenus game selector.
- **Parkour** — floating neon platforms. Void world means a fall = void death
  = respawn at spawn. `environment.void-damage-amount: 4.0` in
  `paper-world-defaults.yml` handles it; no kill-plane command blocks needed.
- **Launchpads** — **vanilla slime blocks**. An entity landing on a slime block
  is bounced upward; that is the whole feature, at zero plugin cost. For
  directional boosts use at most 2–3 repeating command blocks (see
  `docs/02-PLUGIN-LIST.md` → "Launchpads without a plugin").
- **Holograms** — *not* used. Every hologram line is an armour-stand entity that
  ticks forever. CyberCraft puts its branding in the TAB sidebar, the
  header/footer and the DeluxeMenus titles instead.
- **Compass** — from the `lobby` EssentialsX kit. DeluxeMenus cannot bind a
  click on a plain item, so either add the tiny **ItemJoin** plugin (world-scoped
  to the lobby) or skip the item entirely and let `/menu` plus the selector NPC
  do the job. Both are documented in
  `server/plugins/DeluxeMenus/gui_menus/gameselector.yml`.

---

## 7. Per-world settings map

Three files hold per-world settings. Keep them consistent — a world renamed in
one file and not the others silently loses its overrides.

| File | Holds | Source in this repo |
|---|---|---|
| `spigot.yml` | view/simulation distance, activation ranges, merge radius, despawn rates, hopper/arrow timings | `server/spigot.yml` → `world-settings.<world>` |
| `purpur.yml` | gameplay toggles: mob-spawning categories, armour-stand ticking, idle timeout | `server/purpur.yml` → `world-settings.<world>` |
| `<world>/paper-world.yml` | Paper overrides: anti-xray, weather, world ticking when empty | `server/per-world/<world>/paper-world.yml` |

Apply the third set with:

```bash
setup/apply-per-world-configs.sh /path/to/server
```

then restart.
