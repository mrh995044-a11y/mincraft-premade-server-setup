# 10 — Elemental SMP Gamemode (`CyberElementalSMP`)

**Elemental SMP** runs in its own isolated survival world group
(`elemental_smp`, `elemental_smp_nether`, `elemental_smp_the_end`) powered by
the custom, lightweight **`CyberElementalSMP`** Paper/Purpur 1.21.11 plugin
included in [`plugins-src/CyberElementalSMP/`](../plugins-src/CyberElementalSMP).

Because it hooks directly into **Vault** (using EssentialsX economy + Jobs
Reborn + QuickShop + CrazyAuctions + GriefPrevention) instead of installing a
heavy scripting framework like Skript, it adds virtually zero idle CPU overhead
on 2 vCores.

---

## 1. Element Selection & Persistence

- **First entry:** When a player enters `elemental_smp` (or `elemental_smp_nether`
  / `elemental_smp_the_end`) without an element assigned, an interactive
  **Element Selection GUI** opens after 12 ticks: **Fire**, **Water**,
  **Earth**, or **Air**.
  *(Scoped via `prompt-only-in-enabled-worlds: true` so it never pops up over
  AuthMe's `/login` screen in Cyber-Lobby.)*
- **Storage:** Each player's element, upgrade level (`1..3`), stored reroll
  tokens, and selection timestamp are cached in memory and persisted in
  `plugins/CyberElementalSMP/players.yml`.
- **World-scoping:** Passive buffs and active abilities only run inside
  `enabled-worlds` (`elemental_smp*`). Leaving for Cyber-Lobby, Cyber-Survival,
  or PvP arenas clears the element's potion buffs immediately.

---

## 2. Passive Buffs & Right-Click Empty-Hand Abilities

Right-click with an **empty main hand** (skipping chests, doors, buttons, and
other interactable blocks; optional `abilities.require-sneak: true` toggle in
`config.yml`) to cast your element's active ability:

| Element | Passive Buff | Active Ability | Lv.1 Cooldown | Lv.2 Cooldown | Lv.3 Cooldown |
|---|---|---|---:|---:|---:|
| **Fire** | Permanent **Fire Resistance** | Shoots a safe non-griefing **Fireball** (`6.0 / 8.5 / 11.0` AoE damage + brief burn, never breaks blocks) | `15s` | `12s` | `9s` |
| **Water** | **Conduit Power** + **Dolphin's Grace** while in water or rain | **Tidal Dash** forward in water or rain + heals **4 hearts** (`8.0` HP at Lv.1, `+0.5` heart/level + splash surge at Lv.2/3) | `20s` | `16s` | `12s` |
| **Earth** | Permanent **Resistance I** | **Seismic Slam**: damages (`4.0 / 6.5 / 9.0`), launches nearby enemies upward, and traps them briefly (`3s / 4s / 5s`) in temporary **cobwebs & dirt** that auto-restore | `25s` | `20s` | `15s` |
| **Air** | Permanent **Speed I** + **No Fall Damage** | **Wind Burst Leap**: launches high with `GUST` particles & wind burst sound (`0 / 2.5 / 4.5` radial knockback damage at Lv.2/3) | `12s` | `9.5s` | `7s` |

### Protection & Safezone Safety

- **Fireballs** disable terrain explosions (`yield: 0`, `incendiary: false`) and
  check `EntityDamageByEntityEvent` before damaging targets.
- **Earth traps** check `EntityDamageByEntityEvent` per target (so WorldGuard
  `pvp: deny` spawn zones and protected claims are never launched or webbed),
  only place blocks into `AIR`/replaceable vegetation, block item drops if broken
  early, and restore every temporary block on timer **and** inside `onDisable()`.

---

## 3. Vault Economy: Upgrades & Reroll Shop

All costs and scaling numbers are configurable in
`server/plugins/CyberElementalSMP/config.yml`:

| Action | Command / GUI | Default Price | Effect |
|---|---|---:|---|
| **Upgrade to Level 2** | `/element upgrade` | `$25,000` | Cuts cooldown, boosts ability damage / power |
| **Upgrade to Level 3** | `/element upgrade` | `$75,000` | Max tier cooldown reduction & damage |
| **Buy Reroll Token** | `/element shop` | `$15,000` | Grants a tagged `Element Reroll Token` (right-click in hand or redeem in `/element`) |

Pressing `Esc` on the reroll selection screen preserves your token safely —
tokens are only consumed once you click a new element.

---

## 4. Commands & Permissions

| Command | Permission | Description |
|---|---|---|
| `/element` (`/el`, `/elements`) | `elementalsmp.use` (`default`) | Opens Elemental SMP Main Menu (or Element Selector if none chosen) |
| `/element upgrade` | `elementalsmp.upgrade` (`default`) | Opens Level 1 → Level 3 Vault upgrade GUI |
| `/element shop` | `elementalsmp.shop` (`default`) | Opens Reroll Token shop GUI (buy or buy & reroll now) |
| `/element select` | `elementalsmp.select` (`default`) | Opens initial Element Selection GUI if no element is set yet |
| `/element reroll <player>` | `elementalsmp.reroll` (`admin`) | Admin reset: clears `<player>`'s element (and resets level if configured) and prompts re-selection |
| `/element give <player> [amount]` | `elementalsmp.givetoken` (`admin`) | Gives physical Reroll Token item(s) |
| `/element reload` | `elementalsmp.reload` (`admin`) | Reloads `config.yml` |

---

## 5. Building & Installing

1. **Build the plugin jar** (Java 21 + Maven, or via GitHub Actions workflow `.github/workflows/build-elementalsmp.yml`):
   ```bash
   cd plugins-src/CyberElementalSMP
   mvn -B clean package
   cp target/CyberElementalSMP-1.0.0.jar /opt/cybercraft/plugins/
   ```
2. **Copy server configs** (`server/plugins/CyberElementalSMP/config.yml` and `players.yml` are already staged under `server/plugins/`).
3. **Create the 3 worlds** with `setup/worlds-setup.txt` (`elemental_smp`, `elemental_smp_nether`, `elemental_smp_the_end`).
4. **Apply per-world Paper configs** with `./setup/apply-per-world-configs.sh /opt/cybercraft`.
5. **Run setup scripts**: `setup/luckperms-setup.txt` and `setup/elemental-smp-setup.txt` (Multiverse-Inventories isolation, spawn protection, optional NPC).
6. **Pre-generate worlds** using `setup/pregenerate.sh` (`radius 3500` overworld, `1500` nether/end) before uninstalling Chunky.
