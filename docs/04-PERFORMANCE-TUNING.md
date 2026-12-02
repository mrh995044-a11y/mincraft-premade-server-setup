# 04 — Aggressive Anti-Lag & CPU/RAM Optimisation

Every setting below ships pre-configured. This document explains **what each
one buys you**, so you can defend the numbers and know which ones to reach for
when something goes wrong.

The five files, in order of impact:

| Rank | File | What it controls | Headline wins |
|---|---|---|---|
| 1 | `spigot.yml` | Entity activation/tracking, merge radius, despawn rates, tick limiters | `entity-activation-range`, `merge-radius`, `max-entity-collisions` |
| 2 | `bukkit.yml` | **Mob caps** and spawn-attempt frequency | `spawn-limits`, `ticks-per.monster-spawns` |
| 3 | `config/paper-world-defaults.yml` | Paper's per-entity/per-chunk behaviour | `inactive-mob-goal-selector-throttle-rate`, `max-entity-collisions`, `redstone-implementation`, `alt-item-despawn-rate` |
| 4 | `server.properties` | Distances and compression | `view-distance=6`, `simulation-distance=4` |
| 5 | `purpur.yml` | Purpur's extra toggles | `tps-catchup: false`, `idle-timeout.tick-nearby-entities: false` |

---

## 1. View & simulation distance

```properties
view-distance=6        # 96 blocks rendered
simulation-distance=4  # 64 blocks ticked
```

**`view-distance=6`** — each chunk of view distance costs *quadratically* more
than the last, because the server must track and send every entity in every
visible chunk. Going from 10 → 6 cuts the per-player chunk count from 441 to
169 (**−62 %**) and the tracked-entity work by a similar factor. On 2 vCores
this is the single biggest win available, and 96 blocks is still far enough
that a survival world does not feel claustrophobic.

**`simulation-distance=4`** — outside 64 blocks, **nothing ticks**: no mob AI,
no hopper transfers, no crop growth, no fire spread. Mobs outside this range
are still *rendered* (they are inside view distance) but frozen. Combined with
`mob-spawn-range: 4` in `spigot.yml`, the server also stops *trying* to spawn
mobs in chunks it cannot tick.

> Vanilla's client UI offers 5–32. Paper accepts lower values; 4 works and is
> a well-established optimisation for small hosts. If you ever want to go
> further, 3 is the practical floor — below that, spawn chunks stop ticking
> reliably and item frames/paintings flicker.

**Per-world refinement** (`spigot.yml → world-settings.<world>`):

| World | view | sim | Rationale |
|---|---:|---:|---|
| `world` (lobby) | 5 | 4 | Compact hub; 5 chunks covers any sensible build |
| `cyber_survival` | 6 | 4 | Full settings — this is where players explore |
| `cyber_survival_nether` | 6 | 4 | Nether is dense; 6 keeps portals visible |
| `cyber_survival_the_end` | 6 | 3 | Almost nothing ticks in the End |
| `bedwars_arena1` | 5 | 4 | Arenas are ~120 blocks |
| `skywars_arena1` | 5 | 4 | Islands are ~80 blocks |
| `duels_arena1` | 5 | 3 | Duels arenas are ~40 blocks |

---

## 2. Entity & mob limits

### 2.1 Mob caps — `bukkit.yml → spawn-limits`

These are **per-player** caps (scaled by players in the world, clamped
server-wide). Vanilla defaults will saturate two cores at ~25 players.

| Category | Vanilla | CyberCraft | Change |
|---|---:|---:|---|
| `monsters` | 70 | **20** | **−71 %** |
| `animals` | 10 | **6** | −40 % |
| `water-animals` | 5 | **3** | −40 % |
| `water-ambient` | 20 | **4** | **−80 %** |
| `water-underground-creature` | 5 | **2** | −60 % |
| `axolotls` | 5 | **2** | −60 % |
| `ambient` | 15 | **4** | **−73 %** |

Hostile mob AI is the most expensive per-entity work the server does
(pathfinding, target selection, navigation). Cutting `monsters` from 70 → 20 is
the highest-leverage number in this whole repository. Players do not notice:
20 hostile mobs within 64 blocks is still a dangerous night.

`water-ambient` (fish, squid, glow squid) at −80 % is free performance — they
are eye-candy with real per-tick AI cost.

`ambient` (bats) at −73 %: bats are cheap individually and add up badly in
large caves.

> **Single source of truth.** `config/paper-world-defaults.yml` sets
> `entities.spawning.spawn-limits.*` to `-1`, meaning *"defer to bukkit.yml"*.
> Paper's value wins if both are set, which is the classic cause of "why are my
> mobs capped at a number I never chose?" Only `bukkit.yml` holds real numbers.

### 2.2 Spawn-attempt frequency — `bukkit.yml → ticks-per.monster-spawns`

Vanilla attempts a hostile spawn **every tick**. CyberCraft sets `8`.

The mob cap (20) still fills in well under a second of gameplay, but the spawn
scan — which iterates loaded chunks and tests light/biome/space conditions —
runs **8× less often**. Players will not notice. The CPU graph will.

### 2.3 Entity activation range — `spigot.yml`

Outside these ranges an entity is **inactive**: no AI, no pathfinding, no
target selection. This is the biggest CPU saver in `spigot.yml`.

| Category | Vanilla | CyberCraft | Note |
|---|---:|---:|---|
| `monsters` | 32 | **24** | Hostile AI is the most expensive per-entity work |
| `raiders` | 48 | **32** | Raids are rare; keep them responsive when close |
| `animals` | 32 | **16** | Cows do not need to pathfind 2 chunks away |
| `villagers` | 48 | **16** | Villager POI scanning is notoriously heavy |
| `misc` | 16 | **8** | Item frames, paintings, armour stands, NPCs |
| `water` | 16 | **8** | Drowned, guardians |
| `flying-monsters` | 32 | **24** | Phantoms, ghasts |

Plus:

```yaml
tick-inactive-villagers: false    # the single biggest villager win
ignore-spectators: true           # staff in /vanish stop loading entities
villagers-work-immunity-after: 100
villagers-work-immunity-for: 20
```

`tick-inactive-villagers: false` alone can save **15–25 % CPU** on a
trading-hall-heavy survival world. `ignore-spectators: true` means a staff
member in spectator or `/vanish` is no longer an entity-activation trigger for
everything around them — which is exactly when you are most likely to have a
staff member standing still in a farm.

**`wake-up-inactive`** controls how often a frozen entity is briefly woken so
it can still burn in daylight, despawn, or grow. CyberCraft's values
(`every: 400`, `max-per-tick: 4–8`) are ~3× lazier than vanilla but still
correct.

> **Citizens NPCs** are armour-stand/player entities in the `misc` category.
> At 8 blocks they still render and still run their commands — only
> pathfinding is skipped. The lobby world raises `misc` to 16 so NPCs and
> decorations animate at a comfortable distance.

### 2.4 Entity tracking range — `spigot.yml`

How far away entities are still **sent** to clients. Lower = fewer packets =
less bandwidth **and** less netty CPU.

| Category | Vanilla | CyberCraft |
|---|---:|---:|
| `players` | 128 | **96** (= view-distance 6 × 16) |
| `animals` | 96 | **64** |
| `monsters` | 96 | **48** |
| `misc` | 96 | **32** |
| `display` | 128 | **32** |
| `other` | 64 | **48** |

`monsters` at 48 is safe: you cannot fight what you cannot see, and 48 blocks
is 3 chunks.

### 2.5 Merge radius & despawn — `spigot.yml`

```yaml
merge-radius:
  item: 3.5      # vanilla 2.5  ->  +40% fewer ground-item entities
  exp:  6.0      # vanilla 3.0  ->   2x fewer XP orb entities
item-despawn-rate: 3000   # 2.5 min instead of 5
arrow-despawn-rate: 300   # 15 s instead of 60
trident-despawn-rate: 300
```

**XP orbs are the worst offender on a 2-core box.** A mob grinder can produce
thousands per minute, and every orb is a ticking entity with its own AI and
collision checks. Doubling the merge radius from 3 → 6 halves the orb count
on its own.

### 2.6 Collisions — `config/paper-world-defaults.yml`

```yaml
collisions:
  max-entity-collisions: 2    # vanilla 8
```

Cramming is checked for **every entity pair in a 1-block radius, every tick**.
Going 8 → 2 still stops mobs stacking inside each other but skips ~75 % of the
pair checks. In a crowded survival world this is one of the highest-value keys
in the entire configuration.

Also:

```yaml
entities:
  armor-stands:
    do-collision-entity-lookups: false   # not in the collision pass at all
    tick: false                         # never tick (no gravity/equipment updates)
  markers:
    tick: false
```

Every lobby decoration and every Citizens NPC is an armour stand. These two
keys remove them from two separate per-tick passes.

### 2.7 The hidden gem — `inactive-mob-goal-selector-throttle-rate`

```yaml
entities:
  behavior:
    inactive-mob-goal-selector-throttle-rate: 8    # vanilla: disabled (= every tick)
```

Controls how often the **goal selectors of inactive (out-of-activation-range)
mobs** are ticked. Vanilla ticks them every tick regardless. Setting `8` means
far-away mobs do **1/8th** of their AI work. Players never notice. The CPU
graph drops sharply.

### 2.8 Idle players — `purpur.yml`

```yaml
gameplay-mechanics:
  player:
    idle-timeout:
      tick-nearby-entities: false    # entities near an AFK player stop ticking
      mobs-target: false             # mobs stop targeting them
      update-tab-list: false         # their TAB entry stops being updated
      count-as-sleeping: true        # they count toward the night-skip vote
```

This is Purpur's secret weapon. EssentialsX's `/afk` is **cosmetic** — it
changes a nickname. Purpur's idle-timeout actually **frees CPU**. An AFK player
running a mob grinder therefore costs almost nothing.

---

## 3. Native Paper despawn instead of ClearLag

ClearLag-style plugins work by periodically **scanning every loaded chunk in
every world and deleting entities**. That scan runs synchronously on the main
thread — it *is* the lag spike it exists to prevent, just on a schedule.

Paper has a native, per-entity-type, per-tick-budgeted equivalent:

```yaml
# config/paper-world-defaults.yml
entities:
  spawning:
    alt-item-despawn-rate:
      enabled: true
      items:
        cobblestone: 300          # 15 s
        netherrack: 300
        dirt: 300
        gravel: 300
        rotten_flesh: 300
        bone: 300
        string: 300
        short_grass: 300
        saplings/berries/seeds: 300
        arrows/snowballs/eggs: 300
        # ... see the file for the full list
```

These are exactly the items that actually accumulate — the by-products of
mining, nether mining, mob grinding and tree farming. Each one despawns on its
own timer with **zero scanning**. Legitimate player items (tools, armour, valuables)
are **not** in the list and keep the normal 2.5-minute despawn.

Combined with `merge-radius` and `item-despawn-rate`, this replaces ClearLag
entirely:

| ClearLag feature | Native replacement |
|---|---|
| Periodic item purge | `alt-item-despawn-rate` + `item-despawn-rate` |
| Periodic mob purge | `spawn-limits` + `despawn-ranges` |
| Mob-spawner limits | `bukkit.yml` `spawn-limits.monsters` + `ticks-per.monster-spawns` |
| Item stacking | `merge-radius.item` / `merge-radius.exp` |
| Chunk-entity limit | `chunks.entity-per-chunk-save-limit` |
| "Clearlag command" | `/spark` is not needed — use `/minecraft:kill @e[type=item]` if you must |

### Despawn ranges

```yaml
entities:
  spawning:
    despawn-ranges:
      monster: { soft: 28, hard: 96 }     # vanilla 32 / 128
      creature: { soft: 28, hard: 96 }
      water_creature: { soft: 24, hard: 96 }
      ...
```

With `simulation-distance=4` (64 blocks), anything past ~96 blocks is dead
weight — loaded in RAM but never ticking. Tightening these directly lowers both
RAM and the per-tick entity iteration cost.

---

## 4. Chunk loading & saving

```properties
# server.properties
sync-chunk-writes=false              # async chunk writes - one of the largest I/O stalls there is
max-chained-neighbor-updates=100000  # vanilla 1,000,000 -> caps redstone lag machines at 10%
network-compression-threshold=256    # sweet spot on 2 vCores
```

```yaml
# config/paper-global.yml
chunk-loading-basic:
  player-max-chunk-load-rate: 60.0   # vanilla 100
```

`player-max-chunk-load-rate: 60` matters more on CyberCraft than on a normal
survival server, because **every gamemode switch is a cross-world teleport**.
A mass teleport (20 players hitting "BEDWARS" at once) would otherwise queue
hundreds of chunk loads and stall the main thread.

```yaml
# config/paper-world-defaults.yml
chunks:
  max-auto-save-chunks-per-tick: 12   # vanilla 24
  delay-chunk-unloads-by: 10s
```

`max-auto-save-chunks-per-tick: 12` spreads the 5-minute autosave over twice
as many ticks so a save never monopolises one of your two cores.
`delay-chunk-unloads-by: 10s` stops a player dashing lobby → survival → lobby
from unloading and re-loading the same chunks three times. The survival world
overrides this to `30s` and the arena worlds to `5s`.

---

## 5. Empty worlds cost nothing

```yaml
# server/per-world/bedwars_arena1/paper-world.yml  (and skywars, duels)
unsupported-settings:
  disable-world-ticking-when-empty: true
  ticking:
    chunks: true
    block-entities: true
```

With this set, a world containing **no players performs no chunk ticking and no
block-entity ticking at all**. CyberCraft runs three separate arena worlds;
without this they would each burn CPU 24/7 while empty.

The lobby deliberately keeps it `false` — NPCs, holograms and launchpad command
blocks must keep working in an empty hub.

---

## 6. Redstone — `redstone-implementation: ALTERNATE_CURRENT`

```yaml
# config/paper-world-defaults.yml
misc:
  redstone-implementation: ALTERNATE_CURRENT
  alternate-current-update-order: HORIZONTAL_FIRST_OUTWARD
```

Alternate Current is a from-scratch redstone update algorithm that is
dramatically faster than vanilla's. On a 2-core server with any redstone in
survival, this is worth several percent of tick time by itself. It is
well-tested — it is the basis of the Lithium/Fabric redstone optimisations.

Paper's default is `VANILLA`, so this is a genuine change, not a no-op.

Also:

```yaml
fixes:
  prevent-tnt-from-moving-in-water: true   # kills the water-TNT lag machine
environment:
  optimize-explosions: true                # skips expensive explosion ray tracing
  generate-flat-bedrock: true
tick-rates:
  grass-spread: 4                          # vanilla 1 -> 4x less random-tick scanning
```

---

## 7. Anti-Xray: enabled in exactly one world

```yaml
# config/paper-world-defaults.yml
anticheat:
  anti-xray:
    enabled: false          # OFF everywhere by default
    engine-mode: 1          # the cheap variant
```

```yaml
# server/per-world/cyber_survival/paper-world.yml
anticheat:
  anti-xray:
    enabled: true           # ON in survival only
    engine-mode: 1
```

Anti-Xray is the single most CPU-expensive feature Paper has — it obfuscates
every chunk on every send. You cannot afford it globally on 2 vCores. But on a
cracked server, XRay is the most common cheat and it directly damages your
economy, so CyberCraft pays for it **in the one world where it matters**.

`engine-mode: 1` (hide-blocks) is the cheap variant: it only rewrites the
hidden-block list on chunk send, roughly 1–3 % of tick time.

**If your TPS ever drops below 19.5 and `/spark profiler` shows
`ChunkMap`/`PlayerChunkSender` hot, set this to `false`.** Survival runs
perfectly without it; you just lose XRay protection.

---

## 8. Network & packets

```yaml
# config/paper-global.yml
spam-limiter:
  incoming-packet-threshold: 300    # DROP above 300 pkt/s instead of kicking
misc:
  max-joins-per-tick: 3             # vanilla 5
chunk-system:
  io-threads: -1                    # auto -> 1 IO thread on 2 vCores
  worker-threads: -1                # auto -> 1 worker thread on 2 vCores
```

```yaml
# spigot.yml
commands:
  tab-complete: -1                  # only tab-complete on a single match
settings:
  netty-threads: 4
```

`tab-complete: -1` is major packet-flood protection — on a cracked server,
tab-complete spam is a free CPU-drain DoS.

`incoming-packet-threshold: 300` uses **DROP** rather than KICK: kicking is the
vanilla response and is trivially abused to mass-disconnect a cracked server.
300 packets/sec is ~10× normal gameplay.

Do **not** raise `chunk-system` thread counts. On a 2-core box extra
chunk-system threads just steal time from the main tick loop.

---

## 9. Preventing the death spiral — `tps-catchup: false`

```yaml
# purpur.yml
settings:
  tps-catchup: false
```

**The most important line in `purpur.yml`.**

- `true` (vanilla) → when the server falls behind, it tries to run **extra**
  ticks to catch up. On 2 vCores this is a death spiral: the catch-up work
  makes it fall further behind, which schedules more catch-up work, until the
  server is frozen.
- `false` → the server simply **drops** the missed ticks and keeps going.
  Players see a brief stutter instead of a 40-second freeze.

Paired with `settings.lagging-threshold: 19.0` — Purpur flips its "lagging"
flag as soon as 1-minute TPS drops below 19, so problems surface early instead
of after players have left.

---

## 10. Profiling with Spark (built in)

Do **not** install a profiler plugin. Spark is bundled with Purpur and enabled
in `config/paper-global.yml`.

```text
spark tps                        # 1m / 5m / 15m TPS + MSPT
spark ping                       # world tick times, one line per world
spark health                     # memory + GC summary
spark profiler start             # 30 s CPU profile -> gives you a browser link
spark profiler --timeout 120     # longer profile
spark heapsummary                # what is holding your memory
spark gcmonitor                  # watch GC pauses live
spark activity                   # disk + network I/O per second
```

**How to read a profile:**

1. Run `spark profiler --timeout 60` **while the lag is happening**, not after.
2. Open the link, switch the view to **"Top-of-stack"**.
3. Look at the top 5 entries:
   - `Server thread` / `tick` → normal
   - `ChunkMap` / `PlayerChunkSender` → **view-distance** is too high, or anti-xray
   - `Entity tick` / `Mob` / `Pathfinding` → **mob caps** or **activation range**
   - `Villager` / `Brain` / `POI` → **`tick-inactive-villagers: false`** is not applied
   - `Hopper` / `Container` → **hopper farms**; consider `hopper-can-load-chunks: false`
   - `Packet` / `netty` → **tab-complete / packet flood**; check `packet-limiter`
   - `Chunk I/O` / `RegionFile` → **not pre-generated**; run `setup/pregenerate.sh`
   - `G1` / `Garbage` → heap pressure; check `spark health`
   - A plugin's own class → that plugin is the problem; measure before/after removing it

4. `spark heapsummary` if the profile points at GC — it shows the biggest
   retained object sets by class.

---

## 11. The five settings to reach for first

When TPS drops and you have five minutes, in this order:

1. **`/spark tps`** — is it TPS (a sustained overload) or MSPT (a single spike)?
2. **`/spark ping`** — is *one* world slow? If so, that world's
   `paper-world.yml` / `spigot.yml` override is the place to look.
3. **`/spark profiler --timeout 60`** — what is actually hot?
4. Lower **`view-distance`** by 1 for the affected world (`spigot.yml`).
   It is reversible in seconds and it is the biggest single lever.
5. Confirm **Chunky pre-generation ran**. `chunky progress` in the console.
   Ungenerated terrain is the #1 cause of "server is fine until someone
   explores".

Then work through `docs/07-TROUBLESHOOTING.md`.
