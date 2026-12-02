# Arena build scripts

Three cyberpunk PvP arena worlds built entirely with vanilla `/fill` and
`/setblock` commands — **no WorldEdit, no FAWE, no schematics, no downloads.**

Each script builds **both** formats inside the same world (200–240 blocks
apart, outside each other's view distance and separated by barrier /
WorldGuard boundaries):

- **Part 1 (`0, y, 0`)** — the large **FFA arena**
- **Part 2 (`200+, y, 0`)** — an isolated **1v1 Duels court** (so FFA players
  never interfere with ranked/queued 1v1 duels, while both still share the
  world's 1.21 combat settings, fluid ticking, and chunk cache)

## How to run

1. Create the worlds first (`setup/worlds-setup.txt`) so the folders exist.
2. **Make sure nobody is online.** These are large synchronous block writes;
   with players on you will see a lag spike.
3. Paste the whole `.txt` file for an arena into the **server console**.

Every command is prefixed with `execute in <world> run`, so it works from the
console without you being in that world. If your server build rejects the bare
world name, add the namespace: `execute in minecraft:pvp_mace run ...`.

## What you get

| Script | World | Arena | Part 1 (FFA) | Part 2 (1v1 Duels) |
|---|---|---|---|---|
| `mace-colosseum.txt` | `pvp_mace` | **NEON COLOSSEUM** | 61×61 tiered pit, 4 raised duel pads, barrier ring `r=31` (`y=63..84`) | 35×35 isolated 1v1 pit at `(200, 64, 0)` |
| `spear-abyss.txt` | `pvp_spear` | **ABYSSAL TRENCH** | 73×73 prismarine deck, 25×25 basin, 4 corner pools, 4 open-top Riptide launch columns (`y=59..82`) | 41×41 isolated 1v1 basin + 2 Riptide columns at `(200, 62, 0)` |
| `elytra-skyforge.txt` | `pvp_elytra` | **SKYFORGE** | 9 floating neon islands across 3 altitude bands (`y=64/76/90`), open sky & void | Facing launch islands + central clash platform + 2 sky islands at `(240, 64, 0)`, barrier divider at `x=145` |

## Customising

Every script is plain `/fill`. Change a coordinate, re-run. To rebuild from
scratch, clear the volume first (in <=32k slices):

```text
execute in pvp_mace run fill -35 50 -35 35 90 35 air
```

## Why `/fill` and not a schematic

A `.schem` needs WorldEdit or FAWE to paste, and FAWE is temporary tooling
(`docs/02-PLUGIN-LIST.md` → Tier 8). `/fill` is vanilla: it works cleanly from
the console, the file is human-readable, and you can diff it in git.
