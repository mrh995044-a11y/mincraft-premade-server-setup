# 06 — Install Guide

Two paths: **automated** (`setup/install.sh`) or **manual** (copy the folders
yourself). Both end in the same place.

> **Using Zampto.net hosting (no SSH)?** Follow **`docs/11-ZAMPTO-HOSTING-GUIDE.md`**
> — it covers Zampto's Control Panel, SFTP/Files upload, assigned ports, and the
> 10 GB disk pre-generation limits.

---

## Path A — automated

```bash
git clone <this-repo> cybercraft
cd cybercraft

# 1. Lay out the server directory and fetch the Purpur jar
./setup/install.sh /opt/cybercraft

# 2. Download all API-accessible official plugin jars automatically (plus AuctionHouse & SkyWarsReloaded manually)
./setup/download-plugins.sh /opt/cybercraft --skip-purpur

# 3. First boot - generates world folders and plugin configs
cd /opt/cybercraft && ./start.sh
#    ... wait for "Done (X.XXXs)!" then type:  stop

# 4. Copy the staged per-world Paper configs into the world folders
/opt/cybercraft/../setup/apply-per-world-configs.sh /opt/cybercraft
#    (or, from the repo: ./setup/apply-per-world-configs.sh /opt/cybercraft)

# 5. Start again and paste the setup scripts into the CONSOLE, in order
/opt/cybercraft/start.sh
```

Then continue at **Step 6** below.

---

## Path B — manual

```bash
mkdir -p /opt/cybercraft
cd /opt/cybercraft

# 1. Server jar
curl -fL -o purpur.jar https://api.purpurmc.org/v2/purpur/1.21.11/latest/download

# 2. Copy the whole server skeleton from this repo
cp -a /path/to/repo/server/. /opt/cybercraft/

# 3. Plugin jars
cp ~/downloads/*.jar /opt/cybercraft/plugins/

chmod +x start.sh start-safe.sh
```

---

## Step-by-step (both paths)

### Step 1 — Install Java 21

```bash
sudo apt install openjdk-21-jdk-headless      # Debian/Ubuntu
sudo dnf install java-21-openjdk-headless     # RHEL/Rocky/Alma
java -version                                  # must report 21.x
```

### Step 2 — Get the server jar

Purpur **1.21.11** from <https://purpurmc.org/downloads>. Save it as
`purpur.jar` next to `start.sh` (or use the automated download in
`setup/install.sh`).

> **Why 1.21.11 and not the newest 26.x?** See
> `docs/08-VERSIONS-AND-COMPATIBILITY.md`. Short version: 1.21.11 is the
> latest release on the "1.21+" line the brief asks for, every plugin in
> `docs/02-PLUGIN-LIST.md` supports it, and its config schema is the one this
> repository was validated against. Upgrading later is a documented, low-risk
> step.

### Step 3 — Drop in the plugin jars

Put **only** the jars from `docs/02-PLUGIN-LIST.md` into `plugins/`.
Do **not** copy `plugins/` from an old server — it will bring old configs and
old data with it.

Order does not matter for the files themselves (the list's "Install order"
section is about *boot* dependency, which is automatic), but the jars must all
be present before the first boot so their config folders are created.

### Step 4 — Copy the CyberCraft configs

`install.sh` does this. Manually:

```bash
cp -a server/. /opt/cybercraft/          # from the repo root
```

This overwrites `server.properties`, `bukkit.yml`, `spigot.yml`, `purpur.yml`,
`eula.txt`, `start.sh` and creates `config/` and `plugins/<Plugin>/config.yml`
for every plugin CyberCraft ships a config for.

**Nothing is overwritten that you need.** On a fresh install there are no
existing configs to lose.

### Step 5 — First boot

```bash
cd /opt/cybercraft && ./start.sh
```

Watch for:

```
[12:00:01 INFO]: Preparing level "world"
[12:00:09 INFO]: Preparing start region for dimension minecraft:overworld
[12:00:11 WARN]: Can't keep up! ...       <- normal on first boot, ignore
[12:00:14 INFO]: Done (14.221s)! For help, type "help"
```

Then **stop the server** (`stop`). The point of this boot is to generate the
world folders and every plugin's config directory — including the ones
CyberCraft does not ship configs for.

### Step 6 — Apply the per-world Paper configs

The staged overrides in `server/per-world/<world>/paper-world.yml` cannot live
at their final path in the repo, because the world folders do not exist until
the server creates them.

```bash
./setup/apply-per-world-configs.sh /opt/cybercraft
```

Expected output:

```
  APPLY world                 -> /opt/cybercraft/world/paper-world.yml
  APPLY cyber_survival        -> /opt/cybercraft/cyber_survival/paper-world.yml
  APPLY cyber_survival_nether -> ...
  APPLY cyber_survival_the_end-> ...
  APPLY bedwars_arena1        -> ...
  APPLY skywars_arena1        -> ...
  APPLY duels_arena1          -> ...

Applied: 13  Skipped: 0
```

> The arena worlds will report `SKIP` at this point — they do not exist until
> Step 7 creates them. Re-run this script after Step 7.

### Step 7 — Create the worlds

Start the server again, then paste **`setup/worlds-setup.txt`** into the
console. That creates all twelve missing worlds, imports the lobby, sets per-world
properties, and sets world borders (the `mvb` lines need Multiverse-Border).

Then `stop`, re-run `apply-per-world-configs.sh`, and start again.

### Step 8 — Ranks and permissions

Paste **`setup/luckperms-setup.txt`** into the console. It creates the 8 ranks,
weights, inheritance chain, prefixes and ~180 permission nodes including the
world contexts. Idempotent — safe to re-run.

Verify:

```text
lp listgroups
lp group neon info
```

### Step 9 — PlaceholderAPI expansions

Paste **`setup/placeholderapi-setup.txt`** into the console, then `papi reload`.

### Step 10 — Build the lobby

In-game, in the `world` (Cyber-Lobby) world:

1. **Build the hub** at `0, 64, 0`. Use FAWE if you are pasting a schematic —
   then **remove the FAWE jar and restart**.
2. Stand where new players should land → `mv setspawn`.
3. Paste **`setup/worldguard-setup.txt`** to define the `lobby_spawn` region
   (use the wooden axe to select corners, or `rg pos1` / `rg pos2`).
4. Place the NPCs: stand on each pedestal and run the `/npc create` lines from
   **`setup/lobby-npcs.txt`**.
5. Parkour and launchpads: build them. Launchpads are **vanilla slime blocks**
   — no plugin needed. See `docs/03-WORLD-LAYOUT.md` §6.

### Step 11 — Set up the survival world

```text
mv tp cyber_survival
<fly to your spawn town location>
mv setspawn
```

Then paste the `survival_spawn` region part of `setup/worldguard-setup.txt`.

GriefPrevention needs no setup — players claim with a golden shovel. Do create
an **admin claim** around spawn so it cannot be claimed by players:

```text
/modebypassadmin            # or: /rb admin
<right-click two corners with the golden shovel>
/modebypassstandard         # back to normal mode
```

### Step 12 — Minigame arenas

Work through **`setup/minigames-setup.txt`** (BedWars, SkyWars, 1.8 Duels),
then run **`setup/arena-builds/*.txt`** + **`setup/pvp-modes-setup.txt`** for
Cyber-Mace, Cyber-Spear, and Cyber-Elytra (see `docs/09-PVP-MODES.md`),
and **`setup/elemental-smp-setup.txt`** for Elemental SMP (see `docs/10-ELEMENTAL-SMP.md`). It is a checklist rather than a
paste-in script, because arena setup is positional.

Brief version:

```text
# BedWars1058 - one arena group in the shared void world
bw create <name> bedwars_arena1 2 8 1
bw setlobby <name>
bw setspawn <name> RED      # stand on the red spawn
bw setbed <name> RED        # stand on the red bed
bw setspawner <name> IRON   # stand on the iron generator
...

# SkyWarsReloaded
sw config setworld skywars_arena1
sw createarena <name>
sw setspawn <name> 1
...

# Duels
duel createarena <name> duels_arena1
duel setspawn1 <name> Nodebuff
duel setspawn2 <name> Nodebuff
duel createkit Nodebuff
<hold the kit items>
duel setkitloadout Nodebuff true
...
```

Build the arenas themselves with FAWE (schematics), then **remove FAWE** and
restart.

### Step 13 — Pre-generate the worlds

**With nobody online.** This saturates both cores for hours.

```bash
cat setup/pregenerate.sh     # prints the exact console commands
```

Paste them into the console one world at a time, waiting for each to finish
(`chunky progress`). The survival world at radius 5000 is ~98,000 chunks and
will take several hours on 2 vCores.

Chunky saves its progress, so you can `chunky cancel` and resume later by
re-running `chunky continue`.

**Then uninstall Chunky** — remove the jar and restart. Its job is done and its
listeners are still registered for nothing.

### Step 14 — Backups

```bash
./setup/backup.sh                     # test it once
crontab -e
0 */6 * * * /opt/cybercraft/backup.sh >> /opt/cybercraft/backups/cron.log 2>&1
```

Copy `setup/backup.sh` next to the server first so the cron line is short.
`ionice -c3 nice -n19` keeps it from competing with the JVM for your 2 cores.

### Step 15 — Run as a service (optional but recommended)

```bash
sudo cp setup/cybercraft.service /etc/systemd/system/cybercraft.service
sudo systemctl daemon-reload
sudo systemctl enable --now cybercraft
journalctl -u cybercraft -f
```

Then set `spigot.yml → settings.restart-on-crash: false`, because systemd's
`Restart=always` already does that job.

### Step 16 — Open the port

Only now, after AuthMe + FastLogin are installed and working.

```bash
sudo ufw allow 25565/tcp
```

Point an SRV record or an A record at the box:
`_minecraft._tcp.cybercraft.gg` → `0 5 25565 your.host`.

---

## Final checklist

| # | Check | Command | Expected |
|---|---|---|---|
| 1 | Java 21 | `java -version` | 21.x |
| 2 | Heap 6.5 GB | `spark health` | max 6500 MB |
| 3 | 13 worlds loaded | `mv list` | all thirteen |
| 4 | 8 ranks | `lp listgroups` | 8 groups |
| 5 | Rank tags render | look at Tab | prefixes visible |
| 6 | Scoreboard shows | join the lobby | CyberCraft sidebar |
| 7 | Selector works | `/menu` → click Survival | teleports |
| 8 | Chat format | say something | `CYBERCRAFT \| RANK Name » msg` |
| 9 | Cracked login works | join with a non-premium name | `/register` prompt |
| 10 | Premium auto-login | join with a paid account | straight in, no prompt |
| 11 | 1.8 client joins | join with a 1.8.9 client | connects, no errors |
| 12 | Worlds pre-generated | `chunky progress` | 100 % everywhere |
| 13 | TPS at 20.0 | `spark tps` with players on | 20.0 / 20.0 / 20.0 |
| 14 | Backups run | `./setup/backup.sh` | archive created |
| 15 | No console errors | read `logs/latest.log` | no `ERROR` lines |

---

## Updating later

| Change | Do this |
|---|---|
| Add a rank | `lp creategroup <name>`, `lp group <name> setweight <n>`, `lp group <name> meta setprefix 100 "&x&lTAG"`, then add it to `TAB/config.yml → scoreboard-teams.sorting-types` and `primary-group-finding-list` |
| Add a world | `mv create`, add a `spigot.yml` + `purpur.yml` + `per-world/<name>/paper-world.yml` block, pre-generate it, add it to the relevant Multiverse-Inventories group |
| Raise `max-players` | Only after `spark tps` shows 20.0 at peak |
| Switch to MySQL | `plugins/LuckPerms/config.yml → storage-method: mysql` + the `data:` block (already filled in) |
| Bump the MC version | `docs/08-VERSIONS-AND-COMPATIBILITY.md` |
