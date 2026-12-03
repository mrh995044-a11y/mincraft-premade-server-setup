# 08 — Versions & Compatibility

## 1. What CyberCraft targets

| Component | Version | Why |
|---|---|---|
| **Server** | **Purpur 1.21.11** | The newest release on the "1.21+" line the brief asks for. Every plugin below supports it. Its config schema is the one this repository was validated against. |
| **Java** | **21** (LTS) | Required by Purpur 1.21.x. `start.sh` refuses to boot on anything older. |
| **Client range** | **1.8.x → 1.21.x** | ViaVersion + ViaBackwards + ViaRewind. |

### Why 1.21.11 and not Minecraft 26.x?

Minecraft moved to a year-based versioning scheme (`26.1`, `26.2`, `26.3`), and
Purpur publishes builds for it. CyberCraft still targets 1.21.11 because:

1. **The brief says "1.20.4 or 1.21+".** 1.21.11 is the latest on that line.
2. **Plugin support.** ScreamingBedWars, RealSkywars, Duels Optimised, OldCombatMechanics,
   QuickShop-Hikari, CrazyAuctions, CMILib and Jobs Reborn all support 1.21.11.
   builds. Their 26.x builds exist but are younger, and on a *pre-made* server
   you want the version other people have already found the bugs on.
3. **ViaRewind.** The 1.8 → 26.x translation path is much longer than
   1.8 → 1.21.x and materially more expensive per packet. On 2 vCores that
   difference matters. See §4.
4. **Config schema stability.** The keys in this repository were verified
   against Paper's and Purpur's published reference configs for the 1.21 line.

### Moving to 26.x later

It is a documented, low-risk step:

1. Download the new Purpur jar. **Keep a backup** (`setup/backup.sh`).
2. Boot it once on a **copy** of the server directory, not the live one.
3. Read the console for `Unknown key` warnings — those are the config keys that
   moved. Paper/Purpur ignore unknown keys, so nothing breaks; you just lose
   that setting until you rename it.
4. Check every plugin has a 26.x build **before** you commit. Duels and
   OldCombatMechanics are the two most likely to lag behind.
5. Read `docs/07-TROUBLESHOOTING.md` §11 if anything fails to load.

Do **not** upgrade the live world in place. Chunk format upgrades are
one-way: a world opened by 26.x cannot be opened by 1.21.x again.

---

## 2. Config-file cross-reference

Where each setting lives, and which files were verified against upstream
sources for this repository:

| File | Verified against |
|---|---|
| `server/bukkit.yml` | `PaperMC/Paper` → `paper-server/src/main/resources/configurations/bukkit.yml` |
| `server/spigot.yml` | `PaperMC/Paper` → `SpigotWorldConfig.java` + `SpigotConfig.java` key lists |
| `server/config/paper-world-defaults.yml` | `PaperMC/docs` → `src/config/paper/paper-world-defaults.yml` + `PaperMC/Paper` → `WorldConfiguration.java` |
| `server/config/paper-global.yml` | `PaperMC/docs` → `src/config/paper/paper-global.yml` + `PaperMC/Paper` → `GlobalConfiguration.java` |
| `server/purpur.yml` | `PurpurMC/Purpur` → `PurpurConfig.java` + `PurpurWorldConfig.java` key lists |
| `server/plugins/TAB/*.yml` | `NEZNAMY/TAB` → `shared/src/main/resources/config/*.yml` (TAB v5, `config-version: 8`) |
| `server/plugins/DeluxeMenus/**` | `HelpChat/DeluxeMenus` → `src/main/resources/*_menu.yml` |
| `server/plugins/LuckPerms/config.yml` | `LuckPerms/LuckPerms` → `CommandSpec.java` / `GroupSetWeight.java` / `MetaSetChatMeta.java` |

> Any key that Paper/Purpur does not recognise is **ignored with a warning**,
> not a crash. So if a future build renames a key, you lose that one setting
> and everything else keeps working.

---

## 3. Client compatibility matrix

| Client | Path | Cost | Notes |
|---|---|---|---|
| 1.21.x | direct | none | Native. Best experience. |
| 1.20.x – 1.20.6 | ViaBackwards | low | Full feature parity. |
| 1.19.x – 1.16.x | ViaBackwards | low–medium | Some 1.20+ items render as substitutes. |
| 1.9.x – 1.15.x | ViaBackwards | medium | Offhand, elytra and shields are emulated. |
| 1.8.x | ViaBackwards + ViaRewind | **high** | World height rewritten, 1.9+ features emulated. |
| 1.7.x | ViaRewind | high | Same as 1.8 plus further rewriting. |
| Bedrock | ❌ not supported | — | Would need Geyser + Floodgate, a fourth translation layer. |

Check who is actually on which version at any time:

```text
viaversion list
```

---

## 4. The Via chain, and when to shorten it

```
Client 1.21.x ──► server        (no translation)
Client 1.20.x ──► ViaVersion ──► server
Client 1.8.x  ──► ViaVersion ──► ViaBackwards ──► ViaRewind ──► server
```

Installed in **that order**: ViaVersion first, then ViaBackwards, then
ViaRewind. Reverse the order and none of them load.

**Performance reality check.** ViaVersion's translation runs on **netty
threads, not the main thread** — so it does not cost you tick time. What it
costs is CPU on your two cores, and ViaBackwards/ViaRewind do strictly more
work than ViaVersion because *downgrading* data means rewriting item
components, block states, entity metadata and sound/particle IDs for every
packet.

**If your 1.8 population is small and your CPU is saturated, removing
ViaRewind is the single cheapest optimisation available to you.** It deletes an
entire translation layer. CyberCraft keeps it because "1.8 PvP feel" is a
headline feature (OldCombatMechanics + Duels), but the trade is documented in
`server/plugins/ViaRewind/config.yml`.

---

## 5. Plugin version floor

| Plugin | Minimum | Notes |
|---|---|---|
| LuckPerms | 5.4 | World contexts and `meta setprefix <priority>` syntax are 5.x only. |
| TAB | 5.0 | `config-version: 8`, `scoreboard.scoreboards` designs, `placeholder-refresh-intervals`. TAB 4.x has a completely different schema (`premiumconfig.yml`) — **do not** mix. |
| DeluxeMenus | 1.14 | `register_command`, `click_requirement`, `[takemoney]`. |
| EssentialsX | 2.20 | `essentials.sethome.multiple.<n>`, `essentials.joinfullserver`. |
| Citizens2 | 2.0.43 (`#4250`) | Final Citizens2 CI build bundling `v1_21_R7` (Minecraft 1.21.11) by default (`#4251+` moved `spigot-release` to 26.x only). Pinned in `setup/download-plugins.{py,ps1}`. |
| Vault | 1.7 | Chat + economy bridging. |
| Multiverse-Core | 5.0 | MV4's config format is not compatible with MV5. |
| WorldGuard | 7.0 | `use-player-move-event` exists in 7.x only. |
| GriefPrevention | 16.x | 1.21 support. |
| ScreamingBedWars *(Modrinth)* | 0.2.42+ | Native 1.21.11 Purpur/Paper support, bounded arenas inside `bedwars_arena1`. |
| OldCombatMechanics | 2.8.1+ | Modular 1.21+ config (`modesets` + `worlds`), enabled only in `bedwars_arena1`/`skywars_arena1`/`duels_arena1`. |
| ProtocolLib *(dev-build)* | 5.4.x | 1.21.11 packet hook for FastLogin & QuickShop-Hikari. |
| ViaVersion / ViaBackwards / ViaRewind | current | All three must be from the same generation. |

---

## 6. What CyberCraft does NOT support, and why

| Feature | Why not |
|---|---|
| Bedrock Edition (Geyser) | A fourth translation layer on 2 cores. Add it only after measuring the Via chain alone. |
| Proxies (Velocity/Bungee) | Single-server architecture. See `docs/03-WORLD-LAYOUT.md` §1. |
| MySQL as the default | Adds a second process to feed for a single server. The `data:` blocks in LuckPerms and AuthMe are already filled in if you ever need it. |
| Resource packs | Not required by any config here. If you add one, note `require-resource-pack=false` in `server.properties` and that a forced pack adds a large download on join. |
| Realms / LAN | Not applicable. |

---

## 7. Upgrading checklist

Before any version bump:

```bash
./setup/backup.sh                                  # 1. back up
cd /opt/cybercraft && ./start.sh                   # 2. boot a COPY first
                                                   # 3. read the console for warnings
                                                   # 4. check every plugin has a build
                                                   # 5. only then touch the live server
```

**Chunk formats are one-way.** A world saved by a newer version cannot be
opened by an older one. Never upgrade the live world in place.
