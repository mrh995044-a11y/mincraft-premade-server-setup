# 11 — Uploading & Running CyberCraft on Zampto.net

This guide walks through deploying the complete **CyberCraft** setup
(all 23 worlds, 1.8 + 1.21 PvP modes, Elemental SMP, Hand of God SMP, Horror SMP, and Unstable SMP) on **Zampto.net**
(`dash.zampto.net`).

Because Zampto runs your server inside a **Docker container (`/home/container/`)**
managed through its web Control Panel (Console, Files, Software, Startup,
Allocations, and SFTP) rather than full SSH root access, there are **4 Zampto-specific
things** you must do differently from a raw Linux VPS:

1. **Do NOT use `start.sh` / `install.sh` directly** — Zampto starts Java from the panel's **Startup** tab.
2. **Match `server-port` to your Zampto allocation port** (pre-set to `31604` in `server.properties` — verify it matches your panel's **Allocations** port).
3. **Upload `per-world/<world>/paper-world.yml` via Files/SFTP** (or use our GitHub Actions Zampto bundle where they are pre-staged).
4. **Keep Chunky pre-generation small on Zampto's 10 GB free disk plan** (`2500` overworld instead of `5000+3500`).

---

## Step 1 — Create Your Server on Zampto.net

1. Log in at **<https://dash.zampto.net>** and click **Create Server**.
2. Choose **Server Type:** `Minecraft Paper (Java)`.
3. Allocate your resources (Zampto's free tier includes **8 GB RAM**, **10 GB Disk**, and **2.5 vCores** / **250% CPU** — allocate the full **8 GB RAM** and **10 GB Disk**).
4. Pick a low-ping node (France / Germany / Switzerland depending on your players) and finish creating the server.

---

## Step 2 — Get the Turnkey Server Bundle (All Plugins Included)

> **Why are `.jar` files not committed inside Git?**
> Keeping compiled binaries out of Git keeps the repository fast and lightweight,
> while GitHub Actions (`Build CyberCraft Zampto Bundle`) and `setup/download-plugins.*`
> fetch every official open-source plugin directly from upstream (PurpurMC,
> Modrinth, Hangar, GitHub Releases, official Jenkins) and compile all five
> custom Java 21 plugins (`CyberElementalSMP`, `CyberGodSMP`, `CyberUnstableSMP`,
> `CyberHorrorSMP`, `CyberBootstrap`).
>
> **Zero manual SpigotMC browser downloads are required** — **CrazyAuctions**
> (open-source MIT) and **RealSkywars** (open-source MIT) download automatically!

Pick **either Option A (Browser-Only)** or **Option B (Your PC)**:

### Option A — One-Click Turnkey Zip via GitHub Actions (No PC Tools Needed)

1. Open your GitHub repository → **Actions** tab → **Build CyberCraft Zampto Bundle** → click **Run workflow**.
2. Wait ~1 minute and download the generated **`cybercraft-zampto-bundle`** artifact (`.zip`).
3. Upload the `.zip` directly to Zampto and click **Unarchive** — it **already contains**:
   - **`purpur.jar`** (Purpur 1.21.11)
   - **ALL external plugin jars** (including `ProtocolLib`, `CMILib`, `Jobs`, `CrazyAuctions`, `RealSkywars`, `ScreamingBedWars`, `Duels Optimised`, `LuckPerms`, `Citizens2`, `TAB`, `DeluxeMenus`, `WorldGuard`, `Via*`, `MagicSpells`, `Bending`, `MysticHorror`, `Herobrine`, etc.) + pre-installed PlaceholderAPI expansions (zero AuthMe/FastLogin required — players spawn straight into the lobby)
   - Compiled **`CyberElementalSMP-1.0.0.jar`**, **`CyberGodSMP-1.0.0.jar`**, **`CyberUnstableSMP-1.0.0.jar`**, **`CyberHorrorSMP-1.0.0.jar`**, and **`CyberBootstrap-1.0.0.jar`**
   - Pre-staged **`server/plugins/WorldGuard/worlds/*/regions.yml`** safezones
   - Pre-staged **`<world>/paper-world.yml`** overrides in all 23 world folders

### Option B — Build on Your Own PC

Run the included downloader script inside a clone/download of this repository
(have JDK 21 + Maven installed so `CyberElementalSMP` and `CyberBootstrap` compile automatically):

- **Windows (PowerShell):**
  ```powershell
  mkdir cybercraft-upload
  Copy-Item -Recurse -Force server\* cybercraft-upload\
  .\setup\download-plugins.ps1 -Target .\cybercraft-upload
  ```
- **Linux / macOS / WSL:**
  ```bash
  cp -a server/. ./cybercraft-upload/
  ./setup/download-plugins.sh ./cybercraft-upload
  ```
  Then copy each `server/per-world/<world>/paper-world.yml` into `cybercraft-upload/<world>/paper-world.yml`.

---

## Step 3 — Fix Your Zampto Port in `server.properties`

1. In Zampto's Control Panel, check your **Server Address / Network Allocations** (e.g., `node17.zampto.net:25123` → your port is `25123`).
2. Open `server.properties` before or right after uploading and change:
   ```properties
   server-port=25123
   query.port=25123
   ```
   *(Replace `25123` with your exact Zampto port! Keep `online-mode=false`, `level-name=world`, and `generator-settings={"layers": [], "biome": "minecraft:the_void"}` untouched.)*

---

## Step 4 — Upload Files to Zampto (`/home/container/`)

You can use either Zampto's **Files** tab or **SFTP** (recommended for many small config files):

### Using SFTP (Recommended — FileZilla or WinSCP)

1. In Zampto's panel, open **Settings / SFTP** to copy your **SFTP Host**, **Port** (usually `2022`), and **Username** (password is your Zampto account/panel password).
2. Connect in **FileZilla** or **WinSCP**.
3. On the right pane (`/home/container/`), delete any fresh default `world/` folder if Zampto created one on test start (not needed if blank).
4. Drag the contents of your prepared folder (`purpur.jar`, `server.properties`, `bukkit.yml`, `spigot.yml`, `purpur.yml`, `eula.txt`, `config/`, `plugins/`, and world folders) straight into `/home/container/`.

### Using Zampto Web File Manager (`Files` tab)

1. Zip your prepared server folder contents (`purpur.jar`, `plugins/`, `config/`, `server.properties`, etc. — **not** inside an extra subfolder).
2. Click **Upload** in Zampto's **Files** tab.
3. Click the `...` menu on the `.zip` → **Unarchive**.
4. **Immediately delete the `.zip` file** afterwards so it doesn't waste ~100+ MB of your 10 GB disk!

---

## Step 5 — Configure the Zampto **Startup** Tab

Go to **Startup** in your Zampto panel and verify these settings:

| Startup Field | Value to Set | Notes |
|---|---|---|
| **Docker Image** | **Java 21** (Eclipse Temurin 21) | Mandatory for Purpur 1.21.11 + `CyberElementalSMP` |
| **Server Jar File** (`Server JAR Name`) | `purpur.jar` | Must match the exact jar filename in `/home/container/` |
| **Memory / RAM Flags** | Keep default (`-XX:MaxRAMPercentage=95.0`) or set `-Xms6000M -Xmx6500M` if editable | Leaves ~1.5 GB headroom inside the 8 GB container so Linux never OOM-kills Java |

> **Alternative:** If you prefer Zampto's built-in **Files → Software** button to
> install Purpur/Paper 1.21.11 instead of uploading `purpur.jar`, make sure
> **"No Bulk-Delete — Skip removing existing files"** is checked so your uploaded
> configs and plugins are preserved!

---

## Step 6 — First Boot (100% Automatic via `CyberBootstrap`)

1. Click **Start** in Zampto's **Console** (`eula=true` is already set).
2. Watch the console! After `Done (X.XXXs)!`, **`CyberBootstrap`** runs automatically
   on first boot (`plugins/CyberBootstrap/state.yml` starts at `completed: false`) and:
   - Builds the **Cyber-Lobby Spawn Plaza** at `world (0, 65, 2)` with perimeter railings so players never fall into the void.
   - Creates all **22 additional worlds** (23 total: `cyber_survival*`, `elemental_smp*`, `god_smp*`, `horror_smp*`, `unstable_smp` + 3 custom realms, `bedwars_arena1`, `skywars_arena1`, `duels_arena1`, `pvp_mace`, `pvp_spear`, `pvp_elytra`), applies borders, gamerules, and spawns.
   - Builds **NEON COLOSSEUM** (`pvp_mace`), **ABYSSAL TRENCH** (`pvp_spear`), **SKYFORGE** (`pvp_elytra`) + isolated **1v1 Duel courts**, the **1.8 Duel Colosseum** (`duels_arena1`), and safe waiting platforms in `bedwars_arena1` / `skywars_arena1`.
   - Applies all **8 LuckPerms ranks** & permissions (`setup/luckperms-setup.txt`) — including per-world skill permissions and zero-auth direct lobby spawn.
   - Configures **Multiverse-Inventories** isolation (`lobby`, `survival`, `elemental_smp`, `god_smp`, `horror_smp`, `unstable_smp`, `mace_ffa`, `spear_ffa`, `elytra_ffa`, `duels`, `bedwars`, `skywars`).
   - Reloads **WorldGuard** with the pre-staged `regions.yml` safezones and downloads **PlaceholderAPI** expansions.
   - Spawns all **16 Citizens NPCs** (12 in Cyber-Lobby: `BEDWARS`, `SKYWARS`, `DUELS`, `CYBER-MACE`, `SELECT GAME`, `CYBER-SPEAR`, `CYBER-ELYTRA`, `ELEMENTAL SMP`, `CYBER-SURVIVAL`, `GOD SMP`, `UNSTABLE SMP`, `HORROR SMP`, plus 4 SMP Sanctuary/Oracle NPCs — all supporting left, right, and sneaking clicks for every rank).
   - Builds the **Perpetual-Night Pale Oak Garden Sanctum** in `horror_smp` with Sanctuary Creaking Watchers, a Herobrine Altar Shrine, and strictly isolated `Herobrine` + `MysticHorror` configs.
   - Pre-seeds **7 Duels kits** (`Nodebuff`, `Sumo`, `Boxing`, `BuildUHC`, `Mace`, `Spear`, `Elytra`), **4 Duels arenas**, and **7 queues**.
3. Wait until you see `[CyberBootstrap] [6/6] CyberCraft automatic setup COMPLETE!` — then join right away and play! Subsequent boots skip setup immediately (`state.yml` `completed: true`).

*(Optional later in-game: design custom BedWars team islands/beds/shops inside `bedwars_arena1` via `/bw admin <name> add` and SkyWars maps/chests inside `skywars_arena1` via `/sw`.)*

---

## Step 7 — Important: Chunky Pre-Generation on Zampto's 10 GB Disk

The default `setup/pregenerate.sh` radii (`cyber_survival: 5000` + `elemental_smp: 3500` + Nether + End) generate ~150,000+ chunks (**10–15 GB on disk**), which **WILL fill up Zampto's 10 GB free disk**!

Use these **Zampto-safe Chunky commands** instead (takes ~3–4 GB total, leaving plenty of room for player builds, logs, and plugins):

```text
chunky world cyber_survival
chunky radius 2200
chunky start

chunky world elemental_smp
chunky radius 1800
chunky start

chunky world cyber_survival_nether
chunky radius 750
chunky start

chunky world cyber_survival_the_end
chunky radius 750
chunky start

chunky world elemental_smp_nether
chunky radius 750
chunky start

chunky world elemental_smp_the_end
chunky radius 750
chunky start
```

Also shrink your Multiverse borders in console to match if desired (`mvb cyber_survival set 2200`, `mvb elemental_smp set 1800`).

Once pre-generation finishes:
1. **Delete `Chunky*.jar`** from `/home/container/plugins/` (keep `FastAsyncWorldEdit*.jar` installed — **RealSkywars** requires FAWE/WorldEdit).
2. Delete any leftover `.zip` archives in `/home/container/`.
3. Restart the server and check `/spark tps`!
