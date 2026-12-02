# 11 — Uploading & Running CyberCraft on Zampto.net

This guide walks through deploying the complete **CyberCraft** setup
(all 13 worlds, 1.8 + 1.21 PvP modes, and Elemental SMP) on **Zampto.net**
(`dash.zampto.net`).

Because Zampto runs your server inside a **Docker container (`/home/container/`)**
managed through its web Control Panel (Console, Files, Software, Startup,
Allocations, and SFTP) rather than full SSH root access, there are **4 Zampto-specific
things** you must do differently from a raw Linux VPS:

1. **Do NOT use `start.sh` / `install.sh` directly** — Zampto starts Java from the panel's **Startup** tab.
2. **Match `server-port` to your Zampto allocation port** (usually NOT `25565`).
3. **Upload `per-world/<world>/paper-world.yml` via Files/SFTP** (or use our GitHub Actions Zampto bundle where they are pre-staged).
4. **Keep Chunky pre-generation small on Zampto's 10 GB free disk plan** (`2500` overworld instead of `5000+3500`).

---

## Step 1 — Create Your Server on Zampto.net

1. Log in at **<https://dash.zampto.net>** and click **Create Server**.
2. Choose **Server Type:** `Minecraft Paper (Java)`.
3. Allocate your resources (Zampto's free tier includes **8 GB RAM**, **10 GB Disk**, and **2.5 vCores** / **250% CPU** — allocate the full **8 GB RAM** and **10 GB Disk**).
4. Pick a low-ping node (France / Germany / Switzerland depending on your players) and finish creating the server.

---

## Step 2 — Get the Server Files + Official Plugin Jars

> **Why are `.jar` files not committed inside Git?**
> Proprietary SpigotMC plugins (like **AuctionHouse**) prohibit re-hosting their
> compiled jars in third-party GitHub repos, and downloading directly from
> upstream (PurpurMC, Modrinth, Hangar, GitHub Releases, SpigotMC) guarantees
> clean, non-tampered jars on an offline-mode server.

Pick **either Option A (Browser-Only)** or **Option B (Your PC)**:

### Option A — One-Click Bundle via GitHub Actions (No PC Tools Needed)

1. Open your GitHub repository → **Actions** tab → **Build CyberCraft Zampto Bundle** → click **Run workflow**.
2. Wait ~1 minute and download the generated **`cybercraft-zampto-bundle`** artifact (`.zip`).
3. Unzip it (or upload the `.zip` directly to Zampto and click **Unarchive**).
   - It already contains **`purpur.jar`**, compiled **`CyberElementalSMP-1.0.0.jar`**, all **API-hosted plugins**, all **`server/`** configs, and all 13 pre-placed **`<world>/paper-world.yml`** folders!

### Option B — Download on Your Own PC

Run the included downloader script inside a clone/download of this repository:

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

### Required 2 Manual Browser Downloads (SpigotMC)

SpigotMC's Cloudflare protection blocks automated scripts, so click **Download Now**
in your browser for these 2 plugins and put both `.jar` files in `plugins/`:

1. **AuctionHouse** (by `klugemonkey`):
   <https://www.spigotmc.org/resources/auctionhouse.61836/>
2. **SkyWarsReloaded UPDATED** (by `lukasvdgaag`, 1.21+ support):
   <https://www.spigotmc.org/resources/skywarsreloaded-updated-recoded-1-17-support-new-features-1-8x-1-17x.69436/>

*(If you built via Option B on a machine without Maven/Java 21, also download
`CyberElementalSMP-1.0.0.jar` from **GitHub → Actions → Build CyberElementalSMP**.)*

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

## Step 6 — First Boot, Per-World Configs & Console Setup

1. Click **Start** in **Console**.
2. Wait until you see `Done (X.XXXs)!` — `eula.txt` is already set to `true`.
3. Type `stop` in the console.
4. **Apply / verify per-world Paper configs:**
   - If you used **Option A (`cybercraft-zampto-bundle.zip`)**, check via **Files** that `<world>/paper-world.yml` exists inside `world/`, `cyber_survival/`, `elemental_smp/`, etc.
   - If you uploaded manually (**Option B**), upload each file from `server/per-world/<world>/paper-world.yml` into `/home/container/<world>/paper-world.yml` (the world folders won't exist until after `worlds-setup.txt` creates them — create the worlds first, stop, then upload the matching `paper-world.yml` files!).
5. Start the server again and paste these setup files **one section at a time** into Zampto's **Console** (strip `#` comments if pasting multi-line, or paste block by block):
   1. `setup/worlds-setup.txt` *(creates all 13 worlds & borders)*
   2. `setup/luckperms-setup.txt` *(8 ranks + ~180 permissions)*
   3. `setup/placeholderapi-setup.txt` *(then run `papi reload`)*
   4. `setup/worldguard-setup.txt` *(lobby/survival/arena flags)*
   5. `setup/lobby-npcs.txt` *(in-game / at NPC spots)*
   6. `setup/pvp-modes-setup.txt` + `setup/arena-builds/*.txt` *(Cyber-Mace, Cyber-Spear, Cyber-Elytra)*
   7. `setup/elemental-smp-setup.txt` *(Elemental SMP MV-Inventories isolation)*
   8. `setup/minigames-setup.txt` *(BedWars, SkyWars, 1.8 Duels in-game positions)*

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

Once pre-generation and arena building finish:
1. **Delete `Chunky*.jar` and `FastAsyncWorldEdit*.jar`** from `/home/container/plugins/`.
2. Delete any leftover `.zip` archives in `/home/container/`.
3. Restart the server and check `/spark tps`!
