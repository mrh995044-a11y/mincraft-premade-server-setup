# 10 — Elemental SMP Blueprint (`CyberElementalSMP`)

**Elemental SMP** runs inside its own isolated survival world group
(`elemental_smp`, `elemental_smp_nether`, `elemental_smp_the_end`) anchored by
the **8-Element Convergence Sanctuary** at `elemental_smp (0, spawnY, 0)` and
powered natively by **`CyberElementalSMP`**
([`plugins-src/CyberElementalSMP/`](../plugins-src/CyberElementalSMP)) on Purpur **1.21.11**
with full **1.8 – 1.21+ Java & Bedrock cross-play** support.

---

## 1. The Elemental System (Powers & Abilities)

Players entering `elemental_smp` are greeted by an interactive **Elemental Sanctuary**
GUI where they click any of the **6 Starter Elements** (`Fire`, `Water`, `Earth`,
`Air`, `Lightning`, `Frost/Ice`) — or click **Roll Random Element** — while
multi-tick JOML 3D `BlockDisplay` halos, rings, pillars, and particles animate
every Skill, Fusion Ultimate, and Mythic Weapon strike. Players can also unlock
**Awakened Nature** or craft the **1-of-1 Mythic Shadow/Void Core**!

### Controls & Live ActionBar HUD
While in `elemental_smp*`, a zero-lag ActionBar HUD continuously displays:
`[ELEMENT Lv.X] ✦ Mana/Max | [1:Ready] [2:CD] [3:LOCKED] ⚔Combat`

| Skill Slot | Unlock Tier | Java / Bedrock Triggers | Base Mana Cap / Regen |
|---|---|---|---|
| **Skill 1** | Level 1 (Starter) | **Right-Click** (empty hand) or `/ecast 1` | `100 Mana` · `+8/s` |
| **Skill 2** | Level 2 | **Sneak + Right-Click** (empty hand) or `/ecast 2` | `125 Mana` · `+10/s` |
| **Skill 3 (Ultimate)** | Level 3 | **Press `F`** (empty hand / sneaking) or `/ecast 3` | `150 Mana` · `+12/s` |
| **Ascension Fusion** | Ascension Power `3+` or Tier `3` | **`/element fusion`** or **`/ecast fusion`** | `60 Mana` · `45s CD` |

*(Hold an **Elemental Talisman** in your offhand for `+25 Max Mana`, `+15% Mana Regen`, and `-15% Skill Cooldowns`.)*

---

### 1.1 Standard Elements

#### 1. **FIRE** — *Blazing Vanguard*
- **Passive 1 — Ember Skin:** Permanent **Fire Resistance** (immune to lava & burn ticks).
- **Passive 2 — Blazing Strikes (`Fire Aspect II`):** Every melee hit ignites enemies for **4.0s (`80 ticks`)** with flame particles, and mined Iron, Gold, and Copper ores **auto-smelt** into ingots (when not using Silk Touch).
- **Active Abilities:**
  - **Lv.1 — Ignis Fireball** (`25 Mana` · `10s CD`): Launches a non-griefing magma fireball dealing **`6.0 HP` (3.0♥)** AoE damage across `3.5b` + `3s` burn.
  - **Lv.2 — Flame Dash** (`35 Mana` · `14s CD`): Rockets forward (`1.45` velocity) burning nearby enemies along your dash path for **`5.0 HP` (2.5♥)** + `3s` fire.
  - **Lv.3 — Solar Nova** (`65 Mana` · `26s CD`): Erupts a `6b` ring of solar fire dealing **`11.0 HP` (5.5♥)** + upward knockback + `5s` ignite and grants caster `Absorption I` (`6s`).
- **Weakness — Aquatic Vulnerability:** While submerged in **water or rain**, Fire takes **+25% incoming damage** and deals **−20% damage**.

#### 2. **WATER** — *Abyssal Tidecaller*
- **Passive 1 — Abyssal Affinity:** Permanent **Water Breathing** + **Conduit Power & Dolphin's Grace** while touching water or rain.
- **Passive 2 — Aquatic Regeneration:** Grants **Regeneration I** when standing in water or rain.
- **Active Abilities:**
  - **Lv.1 — Tidal Surge** (`25 Mana` · `12s CD`): Propels forward (`1.55` velocity), heals **`+6.0 HP` (3.0♥)**, and splashes **`4.0 HP` (2.0♥)** to foes within `3.5b`.
  - **Lv.2 — Riptide Vortex** (`40 Mana` · `16s CD`): Pulls enemies within `6b` inward for **`6.5 HP` (3.25♥)** damage + `Slowness II (3s)`.
  - **Lv.3 — Leviathan Maelstrom** (`60 Mana` · `28s CD`): Heals caster (`+8.0 HP`) & allied clanmates (`+6.0 HP`) with `Regeneration II (5s)` while knocking back enemies for **`9.5 HP` (4.75♥)**.
- **Weakness — Desiccation:** Inside **the Nether** or while **on fire**, Water abilities cost **+30% Mana** and Water takes **+20% Fire/Lightning damage**.

#### 3. **EARTH** — *Tectonic Juggernaut*
- **Passive 1 — Titan Hide:** Permanent **Resistance I** (−20% incoming damage).
- **Passive 2 — Stonebreaker's Might (`Haste II`):** Permanent **Haste II** while underground (`Y < 56`) or wielding a pickaxe/shovel.
- **Active Abilities:**
  - **Lv.1 — Seismic Slam** (`30 Mana` · `14s CD`): `5.5b` shockwave dealing **`5.0 HP` (2.5♥)** damage, launching enemies upward, and trapping feet in auto-restoring **cobweb/dirt** (`3s`).
  - **Lv.2 — Obsidian Bastion** (`40 Mana` · `18s CD`): Summons a protective `4s` temporary **Polished Basalt** barrier dome, grants **`Absorption II` (+8.0 HP)**, and knocks attackers back for **`4.5 HP`**.
  - **Lv.3 — Tectonic Fracture** (`65 Mana` · `28s CD`): Fires a `12b` forward earth-spike shockwave dealing **`10.5 HP` (5.25♥)** damage + `Slowness III (3s)`.
- **Weakness — Heavy Burden:** Deals **−15% damage against airborne targets** and suffers `Slowness I` while swimming in water.

#### 4. **AIR** — *Skyborn Tempest*
- **Passive 1 — Skyborn:** **Zero Fall Damage** + permanent **Speed I**.
- **Passive 2 — Gale Reflex:** High-mobility dodging & aerial leap momentum.
- **Active Abilities:**
  - **Lv.1 — Wind Burst Leap** (`20 Mana` · `8s CD`): Vaults skyward with a `4b` radial Wind Charge burst dealing **`3.5 HP` (1.75♥)** + knockback.
  - **Lv.2 — Cyclone Pull** (`35 Mana` · `14s CD`): Fires a `7.5b` range vacuum burst (`4.5b` AoE) launching enemies upward for **`5.5 HP` (2.75♥)**.
  - **Lv.3 — Tempest Tornado** (`60 Mana` · `26s CD`): Summons a `4s`, `7.5b` swirling vortex pulsing 4 waves totaling **`10.0 HP` (5.0♥)** damage + upward spin.
- **Weakness — Grounded Fragility:** Takes **+20% damage from Earth abilities** and deals **−15% melee damage deep underground (`Y < 32`)**.

#### 5. **LIGHTNING** — *Storm Conduit*
- **Passive 1 — Storm Charged:** Immune to **Lightning Bolts** + permanent **Speed I** (**Speed II** during rain or thunderstorms).
- **Passive 2 — Static Discharge:** Every **4th melee strike** discharges a static arc dealing **`+3.0 HP` bonus shock damage** + `Glowing (2s)`.
- **Active Abilities:**
  - **Lv.1 — Voltaic Bolt** (`25 Mana` · `11s CD`): `18b` instant lightning raycast dealing **`6.5 HP` (3.25♥)** (`3b` splash, safe visual bolt).
  - **Lv.2 — Flash Step** (`40 Mana` · `15s CD`): Blinks up to `10b` forward, triggering a `4b` thunder blast for **`6.0 HP` (3.0♥)**.
  - **Lv.3 — Thunderlord's Judgment** (`70 Mana` · `30s CD`): Calls down **3 sequential lightning strikes** across a `6.5b` zone totaling **`13.5 HP` (6.75♥)** + `Weakness I (3s)`.
- **Weakness — Grounding Earth:** Takes **+25% damage from Earth & Ice**, and `Flash Step` is blocked while trapped inside cobwebs.

#### 6. **ICE** — *Permafrost Sovereign*
- **Passive 1 — Permafrost Heart:** Immune to **Powder Snow / Freeze damage** + **Resistance I** while standing on snow or ice blocks.
- **Passive 2 — Frostbite Aura:** Melee strikes inflict **`Slowness I (2s)` + `Freeze (4s)`**; **Sneaking near water** freezes surface blocks (`Frost Walker` ice).
- **Active Abilities:**
  - **Lv.1 — Glacial Lance** (`25 Mana` · `11s CD`): Fast `20b` ice spear projectile dealing **`6.0 HP` (3.0♥)** + `Slowness II (3s)` + `5s` freeze.
  - **Lv.2 — Cryo Prison** (`40 Mana` · `18s CD`): Encases foes in a temporary auto-melting **Packed Ice dome** (`3.5s`) dealing **`5.0 HP` (2.5♥)** + `Slowness II`.
  - **Lv.3 — Absolute Zero** (`65 Mana` · `28s CD`): `7b` blizzard blast dealing **`9.5 HP` (4.75♥)** + `Slowness III (4s)` + `Mining Fatigue I` while granting caster `Absorption I (5s)`.
- **Weakness — Thermal Melt:** Takes **+30% Fire damage**, and Cryo Prisons melt **35% faster** inside the Nether.

---

### 1.2 Rare / Unlockable Elements

Craft and consume a **Light Core** or **Shadow Core** (or capture them during **Server Events**) to permanently unlock these rare elements on your account:

#### 7. **★ LIGHT ★** — *Radiant Seraph*
- **Passive 1 — Solar Halo:** Permanent **Night Vision** + **Regeneration I** when standing in bright daylight (`light >= 12`).
- **Passive 2 — Radiant Smite (`Smite II`):** Deals **+35% bonus damage vs. Undead** and automatically cleanses **Wither, Poison, and Blindness**.
- **Active Abilities:**
  - **Lv.1 — Prism Ray** (`25 Mana` · `11s CD`): `18b` piercing golden beam dealing **`6.5 HP` (3.25♥)** + `Glowing (5s)`.
  - **Lv.2 — Sanctuary Pulse** (`45 Mana` · `18s CD`): Heals caster & allied clanmates within `6b` for **`+7.0 HP` (3.5♥)** while blinding hostiles for **`4.5 HP`**.
  - **Lv.3 — Dawnbreaker Nova** (`70 Mana` · `30s CD`): `6.5b` radiant pillar dealing **`11.5 HP` (5.75♥)** + `Blindness (2.5s)` + grants `Resistance I & Speed II (4s)`.
- **Weakness — Eclipse Vulnerability:** Takes **+25% damage from Shadow** and loses daylight regeneration in deep caves/darkness.

#### 8. **★ SHADOW ★** — *Umbral Assassin*
- **Passive 1 — Umbral Veil:** Permanent **Night Vision** + sneaking in shadows (`light <= 7`) grants **Invisibility + Speed I**.
- **Passive 2 — Soul Leech (`Vampiric Edge`):** PvP/mob kills heal **`+4.0 HP` (2.0♥)**; every **3rd melee strike** applies `Wither I (2.5s)` and steals **`+1.5 HP`**.
- **Active Abilities:**
  - **Lv.1 — Void Fang** (`25 Mana` · `11s CD`): `16b` dark bolt dealing **`6.0 HP` (3.0♥)** + `Blindness I (2s)`.
  - **Lv.2 — Phantom Blink** (`40 Mana` · `16s CD`): Teleports directly behind a targeted enemy within `12b` for **`6.5 HP` (3.25♥)** backstab + `Darkness (2.5s)`.
  - **Lv.3 — Abyssal Domain** (`70 Mana` · `30s CD`): Unleashes an `8b` void field dealing **`11.0 HP` (5.5♥)** + `Darkness & Wither II (4s)` while granting caster `Strength I & Speed II (4s)`.
- **Weakness — Solar Burn:** Takes **+25% damage from Light** and suffers **−10% damage & −25% Mana regen** under bright noon sunlight.

---

## 2. Survival & Progression Mechanics

### 2.1 Leveling, Shards & Cores (`/element upgrade`)
Players begin at **Level 1** (`Skill 1`) and upgrade to **Level 2** (`Skill 2`) and **Level 3** (`Skill 3 Ultimate`) via **two equal progression paths**:

1. **PvP & Mining Core Path (`$0` Vault cost — Right-Click in `/element upgrade`):**
   - **Elemental Shards:** Mining **Diamond, Emerald, or Ancient Debris** (without Silk Touch) has an **8% chance** to drop an **Elemental Shard**. Right-click with **4× Shards** in hand to condense them into **1× Core Fragment**.
   - **PvP Core Drops:** Slaying a rival player in `elemental_smp*` drops **1× Core Fragment** directly.
   - **Upgrades:** **4× Core Fragments** unlocks **Level 2**; **8× Core Fragments** unlocks **Level 3**.
2. **Economy Path (Left-Click in `/element upgrade`):**
   - **Level 2:** **`$25,000`** (via Jobs Reborn, QuickShop, or CrazyAuctions).
   - **Level 3:** **`$75,000`**.

### 2.2 Death & Risk System
- **PvP Level Risk:** Dying to another player drops your Element level by **1** (minimum **Level 1** — you never lose your element or face harsh deathbans), keeping high-tier upgrades meaningful without driving away casual survivalists.
- **Essence Drop:** Victims drop **1× Core Fragment** on PvP death, guarded by a **10-minute anti-farm cooldown** per killer-victim pair.
- **15-Second Combat Tag:** Dealing or taking PvP damage activates a **15s Combat Tag** (`⚔` shown on ActionBar). Combat-tagged players are blocked from `/lobby`, `/hub`, `/spawn`, `/mv tp`, `/home`, and `/tpa`; logging out while tagged results in instant combat-log death.

### 2.3 Custom Crafting Recipes (`/element recipes`)
All 4 essential survival items + 2 Rare Element Cores are registered natively in Minecraft's Crafting Table (`ShapedRecipe`):

1. **Elemental Reroller** (`1x`, `NETHER_STAR`) — Swap your current element at any time (or buy in `/element shop` for `$15,000`).
   ```text
   [Amethyst Shard] [Blaze Powder] [Amethyst Shard]
   [ Blaze Powder ] [   Diamond    ] [ Blaze Powder ]
   [Amethyst Shard] [Blaze Powder] [Amethyst Shard]
   ```
2. **Mana Crystal** (`2x`, `PRISMARINE_CRYSTALS`) — Right-click to restore **`+60 Mana`** (`30s` cooldown; `$2,500` in `/element shop`).
   ```text
   [ Lapis Lazuli ] [Glowstone Dust] [ Lapis Lazuli ]
   [Glowstone Dust] [Amethyst Shard] [Glowstone Dust]
   [ Lapis Lazuli ] [Glowstone Dust] [ Lapis Lazuli ]
   ```
3. **Core Fragment** (`1x`, `MAGMA_CREAM`) — Upgrade element tiers for `$0` or stock up for wars.
   ```text
   [  Gold Ingot  ] [ Ender Pearl  ] [  Gold Ingot  ]
   [ Ender Pearl  ] [   Emerald    ] [ Ender Pearl  ]
   [  Gold Ingot  ] [ Ender Pearl  ] [  Gold Ingot  ]
   ```
4. **Elemental Talisman** (`1x`, `HEART_OF_THE_SEA`) — Hold in **Offhand** for **`+25 Max Mana`**, **`+15% Mana Regen`**, and **`−15% Skill Cooldowns`**.
   ```text
   [   Diamond    ] [Nether Quartz ] [   Diamond    ]
   [Nether Quartz ] [Netherite Scr.] [Nether Quartz ]
   [   Diamond    ] [Nether Quartz ] [   Diamond    ]
   ```
5. **Rare Unlocks (`Light Core` & `Shadow Core`):**
   - **Light Core (`SUNFLOWER`):** `4× Gold Block` corners + `4× Glowstone` edges + `1× Nether Star` center.
   - **Shadow Core (`ECHO_SHARD`):** `4× Crying Obsidian` corners + `4× Phantom Membrane` edges + `1× Nether Star` center.

---

## 3. Worldbuilding & Server Rules

### 3.1 Elemental Clans & Nations (`/element clan`)
Players form Elemental Nations (`max 8 members`) to unite complementary elements (e.g., *Water heals allies + Light pulses Sanctuary + Fire/Lightning frontline*):
- **Land Claiming:** Claims run via **GriefPrevention** (Golden Shovel — safe inside `elemental_smp*`, isolated from `cyber_survival`).
- **Friendly-Fire Protection:** Same-clan players and mutual Allies (`/element clan ally <clan>`) never damage one another with AoE Elemental skills or melee strikes.
- **Commands:** `/element clan create <name> <TAG>`, `invite <player>`, `accept`, `leave`, `ally <clan>`, `war <clan>`, `info`, `list`.

### 3.2 Recurring Server-Wide Events (`/element event`)
Both events spawn automatically on schedule outside `elemental_spawn` (and can be started by staff via `/element event start <convergence|heist>`):

1. **The Elemental Convergence (Every 3 Hours · 8 Min Duration):**
   - A glowing **Convergence Beacon Altar** drops between radius `210–380` in `elemental_smp`, guarded by **Elemental Guardians**.
   - Holding the beacon alone charges capture (`0% → 100%`) to win **2× Core Fragments + `$10,000`** (+ 25% chance at a Rare **Light/Shadow Core**).
2. **Astral Core Heist (Every 6 Hours · 3 Min Chase):**
   - A cursed **Astral Core** manifests in the wild. The player who claims it becomes the **Astral Carrier** (`Glowing` + live coordinate broadcast every `20s`) for **180 seconds**.
   - Slaying the carrier steals the Core; whoever survives until timer expiration wins **1× Rare Light/Shadow Core + 2× Elemental Rerollers + `$25,000`**.

### 3.3 Balanced Competitive Ruleset
1. **No Combat Logging:** Disconnecting or warping while under the **15s PvP Combat Tag** drops your inventory on the spot.
2. **Spawn & Safezone Integrity:** `elemental_spawn` (`±48` blocks) is `pvp: deny` and `build: deny` — spawn-trapping portals or safezone boundaries is prohibited.
3. **No Kill Farming:** Repeated kills on the same player within **10 minutes** yield zero Core Fragments.
4. **No Griefing Claims / Bug Abuse:** Never abuse blocks, chorus fruit, or ability knockback to glitch through GriefPrevention claims.
5. **Cross-Play Fair Play:** Hacked clients, reach mods, killaura, X-ray, and auto-clickers/macro chains are strictly banned across Java & Bedrock (`1.8 – 1.21+`).
6. **Clean Clan Warfare:** Use `/element clan war <clan>` for declared conflicts; do not abuse ally status to betray inside protected bases.
7. **Respect Staff & Community:** Harassment, scamming outside QuickShop/CrazyAuctions, or exploiting dupes results in permanent removal.

---

## 4. Command Reference

| Command | Permission | Description |
|---|---|---|
| `/element` (`/el`) | `elementalsmp.use` (`default`) | Opens Main Hub (or 8-Element Selector if unbonded) |
| `/ecast <1\|2\|3\|fusion>` | `elementalsmp.use` (`default`) | Casts Skill 1, 2, 3, or Ascension Fusion directly (`MagicSpells` uses `/cast <spell>`) |
| `/element upgrade` | `elementalsmp.upgrade` (`default`) | Upgrade Lv.1 → Lv.3 using Vault money or Core Fragments |
| `/element shop` | `elementalsmp.shop` (`default`) | Buy Elemental Rerollers (`$15,000`) & Mana Crystals (`$2,500`) |
| `/element recipes` | `elementalsmp.use` (`default`) | Displays all 6 custom 3×3 crafting recipes |
| `/element clan ...` | `elementalsmp.use` (`default`) | Manage Elemental Nations, allies & wars |
| `/element event ...` | `elementalsmp.event` (`admin`) | Check event status or start `convergence` / `heist` |
| `/element unlock <p> <light\|shadow>` | `elementalsmp.unlock` (`admin`) | Unlock a Rare element for a player |
| `/element give <p> <item> [amt]` | `elementalsmp.givetoken` (`admin`) | Give custom items (`reroll`, `mana`, `fragment`, `talisman`, `lightcore`, `shadowcore`, `shard`, `codex`) |
| `/element reroll <player>` | `elementalsmp.reroll` (`admin`) | Reset a player's element and re-open selection |
| `/element reload` | `elementalsmp.reload` (`admin`) | Reload `config.yml` |
