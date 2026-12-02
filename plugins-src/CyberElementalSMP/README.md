# CyberElementalSMP

Lightweight, single-jar Paper/Purpur **1.21.11** plugin implementing CyberCraft's
**Elemental SMP** gamemode (`elemental_smp`, `elemental_smp_nether`, `elemental_smp_the_end`).

## Features

- **First-join Element Selection GUI** (`Fire`, `Water`, `Earth`, `Air`), stored in `players.yml`
- **Passive buffs** (1s lazy scheduler scoped strictly to enabled worlds):
  - **Fire:** Permanent Fire Resistance
  - **Water:** Conduit Power & Dolphin's Grace while in water or rain
  - **Earth:** Permanent Resistance I
  - **Air:** Permanent Speed I & No Fall Damage
- **Right-click empty-hand active abilities** (skips chests/doors/interactables; respects WorldGuard/GriefPrevention damage cancellation):
  - **Fire:** Safe non-griefing Fireball (15s base cooldown)
  - **Water:** Water/rain dash + 4-heart heal (20s base cooldown)
  - **Earth:** Launches nearby enemies into the air + temporary cobweb/dirt trap with automatic restoration on expiry & shutdown (25s base cooldown)
  - **Air:** Wind-burst high leap with `GUST` particles (12s base cooldown)
- **Vault Economy Upgrades & Reroll Shop:**
  - `/element` — main menu (or element selector if none chosen)
  - `/element upgrade` — upgrade Level 1 → Level 3 (cooldown reduction + ability damage scaling)
  - `/element shop` — purchase `PersistentDataContainer`-tagged Element Reroll Tokens
  - `/element reroll <player>` — admin reset (`elementalsmp.reroll` / `elementalsmp.admin`)
  - `/element give <player> [amount]` — grant Reroll Tokens (`elementalsmp.givetoken`)
  - `/element reload` — reload `config.yml` (`elementalsmp.reload`)

## Build

Requires **Java 21** and **Maven 3.9+**:

```bash
cd plugins-src/CyberElementalSMP
mvn -B clean package
cp target/CyberElementalSMP-1.0.0.jar /path/to/server/plugins/
```

Or run the **Build CyberElementalSMP** GitHub Actions workflow in `.github/workflows/build-elementalsmp.yml`.
