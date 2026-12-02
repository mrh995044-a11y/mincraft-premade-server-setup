# 09 — 1.21 PvP Modes: Mace, Spear & Elytra (FFA + 1v1 Duels)

CyberCraft ships three modern **1.21+ native combat** modes alongside its classic
1.8 Duels (`Nodebuff`, `Sumo`, `Boxing`, `BuildUHC`):

| Mode | World | Arena Build | Mechanics |
|---|---|---|---|
| **Cyber-Mace** | `pvp_mace` | **NEON COLOSSEUM** (`setup/arena-builds/mace-colosseum.txt`) | Mace smash + Wind Burst II, Breach IV swap, Wind Charges, Totems |
| **Cyber-Spear** | `pvp_spear` | **ABYSSAL TRENCH** (`setup/arena-builds/spear-abyss.txt`) | Aquatic Trident combat: Impaling V + Loyalty III spears & Riptide III launch columns |
| **Cyber-Elytra** | `pvp_elytra` | **SKYFORGE** (`setup/arena-builds/elytra-skyforge.txt`) | 3D aerial Elytra + Mace + Wind Burst II + Firework Rockets over open void |

Each mode ships **BOTH formats** inside the same world:

1. **FFA Arena (`0, y, 0`)** — drop-in free-for-all via `/menu` (left-click), lobby
   NPCs, or `/mv tp <player> pvp_<mode>`, using world-scoped EssentialsX kits
   (`/kit mace`, `/kit spear`, `/kit elytra`).
2. **1v1 Duels (`x=200` / `x=240`)** — isolated 1v1 duel court built 200–240 blocks
   away (outside `view-distance` and blocked off by barrier walls / WorldGuard),
   driven by Realized Duels (`/queue`, `/queue join <Kit> 0`, `/menu` right-click).

---

## 1. Why a separate world per mode (and why OCM is OFF)

`duels_arena1`, `bedwars_arena1`, and `skywars_arena1` run **OldCombatMechanics**
(`version: '1.8'`) so 1.8 PvP players get no attack cooldown, no offhand, and 1.8
tool damage.

Putting Mace, Spear, or Elytra in `duels_arena1` would **break all three modes**:

- **Mace** depends on 1.21 fall-smash multipliers, attack timing, and Wind Burst.
- **Spear** depends on `tick-fluids: true` in `purpur.yml` and `disable-ice-and-snow: true`
  in `paper-world.yml` so Riptide pools stay liquid and authoritative.
- **Elytra** depends on offhand Totems/Fireworks and Purpur's per-world `elytra.*`
  and `projectile-offset.wind-charge` settings.

Therefore:

- `server/plugins/OldCombatMechanics/config.yml` **explicitly excludes** `pvp_mace`,
  `pvp_spear`, and `pvp_elytra`.
- Each world carries `disable-world-ticking-when-empty: true` in
  `server/per-world/pvp_*/paper-world.yml`, so empty modes consume **zero** tick CPU.

---

## 2. Arena layouts

All three arenas are built with plain vanilla `/fill` and `/setblock` commands
(`setup/arena-builds/`). No WorldEdit schematic or FAWE paste is needed.

### NEON COLOSSEUM (`pvp_mace`)

- **Part 1 — FFA (`0, 64, 0`):** 61×61 tiered obsidian/blackstone/deepslate fight
  pit with alternating cyan/magenta neon rims, 4 raised 9×9 diagonal duelling pads
  at `(±21, 71, ±21)`, 8 rim megapillars, invisible barrier ring at radius 31
  (`y=63..84`), and spawn pad at `(0, 68, 0)`.
- **Part 2 — 1v1 Court (`200, 64, 0`):** isolated 35×35 tiered pit with facing
  launch plinths at `(188, 67, 0)` and `(212, 67, 0)` and barrier walls (`y=63..84`).

### ABYSSAL TRENCH (`pvp_spear`)

- **Part 1 — FFA (`0, 62, 0`):** 73×73 dark prismarine deck, 25×25×3 central water
  basin, four 13×13 corner pools (`y=59..61`), and four 24-block **Riptide launch
  columns** (`(0,62,-30)`, `(0,62,30)`, `(-30,62,0)`, `(30,62,0)`) fed by water-tight
  submerged entry pools with open tops at `y=83`. Invisible barrier ring (`y=58..95`)
  keeps vertical Riptide launches inside. Spawn pad at `(0, 63, -18)`.
- **Part 2 — 1v1 Court (`200, 62, 0`):** 41×41 aquatic arena with a 17×17 central
  basin, 2 opposing Riptide launch columns (`(200, 62, -16)` and `(200, 62, 16)`),
  and dry spawn pads at `(184, 63, 0)` and `(216, 63, 0)`.

### SKYFORGE (`pvp_elytra`)

- **Part 1 — FFA (`0, 64, 0`):** 9 floating neon islands across 3 altitude bands:
  central 41×41 core (`y=64`) with 4 corner beacon spires & diagonal slime pads,
  4 mid islands (`y=76`, 21×21 on cardinals), and 4 far islands (`y=90`, 15×15 on
  diagonals), plus `sea_lantern` sightlines. **No outer walls** — open sky and void
  are the arena boundary. `view-distance: 7` (`spigot.yml`) gives clear aerial sightlines.
  Spawn pad at `(0, 66, 0)`.
- **Part 2 — 1v1 Court (`240, 64, 0`):** separated from FFA by an invisible barrier
  divider screen at `x=145`. Two facing launch islands at `(202, 77, 0)` and
  `(278, 77, 0)`, central 25×25 clash island at `(240, 64, 0)`, and 2 high flanking
  islands at `(240, 90, ±38)`.

---

## 3. Kits (FFA & 1v1 Duels)

FFA kits live in `server/plugins/Essentials/kits.yml` (15s cooldown) and are
gated by **LuckPerms world contexts** in `setup/luckperms-setup.txt`:

- `essentials.kits.mace` → `world=pvp_mace`
- `essentials.kits.spear` → `world=pvp_spear`
- `essentials.kits.elytra` → `world=pvp_elytra`

Players can never claim `/kit mace`, `/kit spear`, or `/kit elytra` inside
Cyber-Survival or Cyber-Lobby, and Multiverse-Inventories isolates each mode's
inventory.

| Kit | Armour / Mobility | Weapons | Consumables |
|---|---|---|---|
| **`mace`** | Full Netherite (`Protection IV`, `Unbreaking III`, `Feather Falling IV`) | `Density V + Wind Burst II` Mace, `Breach IV + Wind Burst I` Mace, `Sharpness V` Netherite Sword, Shield | 2×64 Wind Charges, 12 Golden Apples, 2 Totems, 16 Steak |
| **`spear`** | Full Diamond (`Protection IV`, `Depth Strider III`, `Respiration III`, `Aqua Affinity`, `Feather Falling IV`) | `Impaling V + Loyalty III` Spear Trident, `Riptide III + Impaling V` Launch Trident, Shield | 12 Golden Apples, 1 Totem, 16 Steak |
| **`elytra`** | Netherite Helm/Legs/Boots (`Protection IV`, `Feather Falling IV`) + **Elytra** (`Unbreaking III`, `Mending`) | `Wind Burst II + Density V` Skysmash Mace, `Breach IV + Wind Burst I` Dive Mace | 2×64 Firework Rockets (`power:1`), 64 Wind Charges, 12 Golden Apples, 1 Enchanted Golden Apple, 2 Totems, 16 Steak |

For 1v1 Duels, `setup/pvp-modes-setup.txt` saves these exact loadouts into Realized
Duels (`Mace`, `Spear`, `Elytra`), enables **Arena Specific**, and binds each kit
strictly to its own court (`mace1`, `spear1`, `elytra1`) with `/duels createqueue 0 <Kit>`.

---

## 4. Setup order

1. Run **`setup/worlds-setup.txt`** (creates `pvp_mace`, `pvp_spear`, `pvp_elytra` and sets world borders).
2. Stop server and run **`./setup/apply-per-world-configs.sh`** (installs `server/per-world/pvp_*/paper-world.yml`).
3. Start server with nobody online and paste each build script into the console:
   - `setup/arena-builds/mace-colosseum.txt`
   - `setup/arena-builds/spear-abyss.txt`
   - `setup/arena-builds/elytra-skyforge.txt`
4. Run **`setup/luckperms-setup.txt`** (grants world-scoped `/kit` + world access).
5. Run **`setup/pvp-modes-setup.txt`** (WorldGuard `__global__` + spawn safezones, `mv setspawn`, `mvinv`, optional spawn NPCs, and 1v1 Duels arenas + queues).
6. Pre-generate all three void worlds with **`setup/pregenerate.sh`** before removing Chunky.
