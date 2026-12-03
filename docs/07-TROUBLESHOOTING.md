# 07 — Troubleshooting

Every symptom below is ordered by how often it actually happens on a
2 vCore / 8 GB server, and each one names the exact file and key to change.

---

## First: gather facts in 60 seconds

```text
spark tps            # TPS 1m / 5m / 15m and MSPT - is it sustained or spiky?
spark ping           # per-world tick time - is ONE world slow?
spark health         # heap used / max, GC pause averages
```

```bash
# from the host
ps -o rss,vsz,cmd -p "$(pgrep -f purpur.jar)"   # is the process near 8 GB?
dmesg | grep -i oom                              # has the kernel killed anything?
free -m                                          # is the page cache gone?
```

Then run a profile **while the problem is happening**:

```text
spark profiler --timeout 60
```

---

## 1. TPS is below 20 (but MSPT is under 50)

**Not actually a problem.** MSPT under 50 means every tick is finishing in
time. A 1-minute TPS of 19.7 with MSPT 38 is a healthy server that had one
hiccup in the last minute. Ignore it.

If MSPT is **over 50**, the tick loop genuinely cannot keep up. Go to §2.

---

## 2. MSPT over 50 — find the hot path

`spark profiler --timeout 60` → "Top-of-stack" view. Match the top entry:

| Top of stack | Cause | Fix |
|---|---|---|
| `ChunkMap` / `PlayerChunkSender` / `ChunkHolder` | View distance too high, or anti-xray | Drop `view-distance` by 1 in `spigot.yml` for the affected world. If still hot, set `anticheat.anti-xray.enabled: false` in `per-world/cyber_survival/paper-world.yml`. |
| `Entity tick` / `Mob` / `Pathfinding` / `GoalSelector` | Too many mobs, or they are ticking when they should not be | Lower `bukkit.yml → spawn-limits.monsters`. Check `spigot.yml → entity-activation-range.monsters`. Confirm `paper-world-defaults.yml → entities.behavior.inactive-mob-goal-selector-throttle-rate: 8` is present. |
| `Villager` / `Brain` / `Poi` / `ValidateNearbyPoi` | Villager AI | `spigot.yml → entity-activation-range.tick-inactive-villagers: false`. Then `paper-world-defaults.yml → tick-rates.behavior.villager.validatenearbypoi: -1`. |
| `Hopper` / `Container` / `BlockEntity` | Hopper farms | `spigot.yml → hopper-can-load-chunks: false`. Consider `hopper-transfer: 16` (breaks some farms). |
| `Packet` / `netty` / `PacketListener` | Packet flood or tab-complete spam | `spigot.yml → commands.tab-complete: -1`. `paper-global.yml → spam-limiter.incoming-packet-threshold: 300`. Check ViaVersion `max-pps`. |
| `Chunk I/O` / `RegionFile` / `ChunkRegion` | **World not pre-generated** | Run `setup/pregenerate.sh`. This is the #1 cause of "fine until someone explores". |
| `G1` / `Garbage` / `G1CollectedHeap` | Heap pressure | `spark heapsummary`. Find the biggest retained set. Usually one plugin caching too much. Drop to `start-safe.sh` (6 GB) if the OS is tight. |
| `Level` / `tick` / `ServerLevel` with no clear plugin | Too many worlds ticking | Confirm `per-world/<arena>/paper-world.yml → unsupported-settings.disable-world-ticking-when-empty: true` is applied. |
| A plugin's own class name | **That plugin is the problem** | Remove it (or measure before/after). On 2 vCores, "nice to have" plugins are the usual culprit. |

---

## 3. Server freezes for seconds at a time, then recovers

Almost always one of three things:

### 3a. Chunk generation
A player flew into ungenerated territory. **Fix:** run `setup/pregenerate.sh`.
**Confirm:** `spark ping` will show one world spiking.

### 3b. A Full GC
**Confirm:** `spark gcmonitor` shows `Pause Full` lines.
**Fix:** `spark heapsummary` to find the retained set. A Full GC on a
correctly-flagged 6.5 GB heap means something is holding a large reference —
usually a plugin caching player or chunk data. Also check that
`-XX:+DisableExplicitGC` is in your start command (a plugin calling
`System.gc()` otherwise forces a full collection).

### 3c. Console output
Every console line is a **synchronous write on the main thread**. A plugin
spamming warnings can freeze a 2-core server by itself.
**Fix:** `logs/latest.log` — see what is being written. Then suppress it:
`purpur.yml → settings.logger.suppress-*: true` (already set),
`bukkit.yml → warn-on-overload: false` (already set),
`spigot.yml → settings.log-villager-deaths: false` (already set).

---

## 4. The server is stuck in a "death spiral"

Symptom: TPS keeps falling, players time out, `Can't keep up!` repeats, and
restarting is the only way out.

**Cause:** `tps-catchup`. When the server falls behind, it schedules *extra*
ticks to catch up. On 2 vCores the catch-up work makes it fall further behind,
which schedules more catch-up work.

**Fix:** `purpur.yml → settings.tps-catchup: false` (already set in this repo).
With it `false`, the server drops missed ticks and keeps going — a stutter
instead of a freeze.

If you are already in the spiral and `tps-catchup` is somehow `true`:
`purpur reload` after fixing the file, or restart.

---

## 5. OutOfMemoryError / the JVM was killed

### 5a. `java.lang.OutOfMemoryError: Java heap space`
The heap (6.5 GB) is genuinely full.
- `spark heapsummary` — find the biggest retained set.
- A plugin is usually the cause. Remove it or raise nothing.
- If it is legitimately full (many worlds, many players), you need more RAM —
  but check first that the worlds are pre-generated; ungenerated chunks held
  in memory are a common false signal.

### 5b. `OutOfMemoryError: GC overhead limit exceeded`
G1 could not reclaim enough. Almost always **to-space exhaustion**.
- Confirm `-XX:G1ReservePercent=20` and `-XX:InitiatingHeapOccupancyPercent=15`
  are in your start command. They are what prevents this.
- Confirm `-Xms` == `-Xmx` (no heap resizing).

### 5c. `OutOfMemoryError: Metaspace`
Too many plugin classes. Rare with 25 plugins; means a plugin is leaking
classloaders. Identify with `spark heapsummary`, then remove it.

### 5d. The process just **vanishes** — no Java stack trace, server restarts
That is the **kernel OOM-killer**, not the JVM.
**Confirm:**
```bash
dmesg | grep -i "killed process"
# or
journalctl -k | grep -i oom
```
**Fix:** switch to `start-safe.sh` (6 GB heap). The JVM's non-heap overhead
(metaspace + code cache + GC structures + thread stacks + netty buffers) is
~900 MB; 6.5 + 0.9 = 7.4 GB, leaving only 800 MB for the OS and the page cache.
If anything else runs on the box, that is not enough.

Also confirm `MemoryMax=7800M` in `setup/cybercraft.service` if you use systemd.

---

## 6. Players cannot join

| Symptom | Cause | Fix |
|---|---|---|
| "Outdated client" | Via chain missing or out of order | Install ViaVersion → ViaBackwards → ViaRewind, **in that order**, then restart. |
| "Outdated server" | ViaVersion too old for the client | Update ViaVersion. |
| 1.8 clients disconnect immediately | ViaRewind missing | Install ViaRewind. Check `logs/latest.log` for a protocol error. |
| "Your username contains illegal characters. Allowed chars: A-Za-z0-9_" | AuthMe `allowedNicknameCharacters` missing regex brackets/quantifier | `plugins/AuthMe/config.yml → settings.restrictions.allowedNicknameCharacters: '[a-zA-Z0-9_]*'` (then `authme reload`). |
| Cracked player using a Mojang-owned username gets "Invalid session" on 1st join | FastLogin tried Mojang auth first | Keep `FastLogin/config.yml → secondAttemptCracked: true` so the 2nd join connects as cracked. |
| Everyone is prompted to `/register` even premium accounts | FastLogin not installed, or `autoLogin: false` | Install FastLogin (requires ProtocolLib on standalone servers). Check `FastLogin/config.yml → autoLogin: true`. |
| Premium players lose their skin | `premiumUuid: false` | `FastLogin/config.yml → premiumUuid: true`. |
| Anyone can log in as anyone | **AuthMe not installed** | Install AuthMeReloaded **immediately**. With `online-mode=false` this is a full account takeover. |
| "You are not whitelisted" | `white-list=true` | `server.properties → white-list=false`. |
| "Server is full" with 0 players | `max-players` too low, or a connection-throttle backlog | Raise `max-players`. Note `bukkit.yml → connection-throttle: 4000` will reject rapid reconnects — that is intentional (reconnect-flood protection). |
| Join takes 20+ seconds | Chunk loading during the join | Confirm the lobby world is pre-generated. Lower `paper-global.yml → chunk-loading-basic.player-max-chunk-load-rate` is not the answer — pre-generation is. |
| Join works but the player falls through the world | Lobby is a void world with no spawn platform | Build the platform at `0,64,0`, then `mv setspawn`. |

---

## 7. Chat, ranks and colours

| Symptom | Cause | Fix |
|---|---|---|
| Colours show as literal `&b` | Wrong dialect for that file | `server.properties` / `spigot.yml` / `bukkit.yml` need `\u00A7`, not `&`. See `docs/05-RANKS-AND-BRANDING.md` §5. |
| Prefix does not appear in chat | Vault missing, or EssentialsChat not installed | Install **Vault**. It is what bridges LuckPerms → EssentialsChat. |
| Prefix appears in Tab but not chat | EssentialsChat `format` is missing `{PREFIX}` | `plugins/EssentialsChat/config.yml → chat.format`. |
| `{PREFIX}` renders literally | EssentialsChat version mismatch | Update EssentialsChat to match your EssentialsX version. |
| Tab list is unsorted / everyone is at the bottom | `sorting-types` group names wrong | `TAB/config.yml → scoreboard-teams.sorting-types` must list the LuckPerms group names **in lowercase**: `owner,admin,mod,helper,overlord,neon,cyber,default`. |
| Rank change takes 2 s to show | That is by design | `TAB/config.yml → permission-refresh-interval: 2000`. Lower it if you care; it costs Vault round-trips. |
| Players see the wrong scoreboard in an arena | `display-condition` world name mismatch | The world name in `TAB/config.yml` must match the **folder name** exactly (`bedwars_arena1`, not "BedWars"). |

---

## 8. Worlds and inventories

| Symptom | Cause | Fix |
|---|---|---|
| `/mv tp` says "you don't have access" | `mv conf enforceaccess true` and no `multiverse.access.<world>` | Already granted in `setup/luckperms-setup.txt`. Re-run it. |
| Inventory carries over between worlds | Multiverse-Inventories group missing | Group the worlds correctly — see `docs/03-WORLD-LAYOUT.md` §4. |
| Inventory **does not** carry from survival → nether | Not in the same MVI group | Put `cyber_survival`, `cyber_survival_nether`, `cyber_survival_the_end` in one group. |
| A world's overrides are ignored | World folder name mismatch | The key in `spigot.yml` / `purpur.yml` / `per-world/` must match the **folder name** exactly, case-sensitively. |
| `paper-world.yml` changes do nothing | Not applied | `setup/apply-per-world-configs.sh` then **restart** (not reload). |
| Arena world is laggy with nobody in it | `disable-world-ticking-when-empty` not set | `per-world/<arena>/paper-world.yml → unsupported-settings.disable-world-ticking-when-empty: true`. |
| Players fall out of the arena | No WorldGuard `exit deny` | `setup/worldguard-setup.txt` §3. |

---

## 9. Minigames

| Symptom | Fix |
|---|---|
| BedWars arena does not appear in `/bw list` | Arena was not saved with `/bw admin <arena> save`. Finish setup (`pos1`, `pos2`, `lobby`, `spec`, `team`, `spawner`, `store`) and run `/bw admin <arena> save`. |
| BedWars arena is unbreakable | It is in a WorldGuard region with `build deny`. Arena interiors need `passthrough allow` — see `setup/worldguard-setup.txt` §3. |
| SkyWars does not regenerate the arena | The arena is bigger than the world border, or the world is not a void world. Keep arenas under 128 blocks and inside the 300-block border. |
| Duels kit is empty | `duel setkitloadout <kit> true` was run without the items in hand. Hold the items, then run it. |
| 1.8 combat does not feel like 1.8 | OldCombatMechanics `worlds:` list does not include the arena world, or `version` is not `1.8`. |
| Attacking feels laggy in arenas | OldCombatMechanics is **also** enabled in that world *and* `no-hit-cooldown` is off. Check `OCM/config.yml`. |
| Players cannot break blocks in the arena lobby | Correct — that is a WorldGuard `build deny`. It is intentional. |

---

## 10. Economy

| Symptom | Fix |
|---|---|
| `/balance` says "no economy" | Vault or EssentialsX missing. EssentialsX *is* the economy here — no separate eco plugin. |
| Jobs pay nothing | `Jobs/config.yml → general.EconomyAsync: true` and Vault installed. Also check the job is enabled and the action is in the job's `config.yml`. |
| Auction house is empty / broken | CrazyAuctions needs Vault. Check `logs/latest.log`. |
| Rank shop takes money but does not promote | The `[console] lp user ... parent set ...` line is missing or the group name is wrong. Check `gui_menus/rankshop.yml`. |
| Rank shop promotes but does not take money | `[takemoney]` comes **after** the `lp` command in `left_click_commands`. Reorder so the money check (`click_requirement`) gates the click. |
| Money values look absurd | `Jobs/config.yml → MoneyLevelCurve` is above 1.0, or a job has no `MaxLevel`. |

---

## 11. Startup problems

| Symptom | Fix |
|---|---|
| `Unsupported class file major version` | Java is too old. Purpur 1.21.x needs Java 21. |
| `Error: Unable to access jarfile` | `start.sh` is not next to the jar, or the jar is not named `purpur.jar`. `start.sh` picks the newest `*.jar` in its own directory if `purpur.jar` is absent. |
| Server boots but immediately stops | `eula.txt` missing or `eula=false`. CyberCraft ships it pre-accepted. |
| Plugins fail to load | Check `logs/latest.log` for `Could not load 'plugins/X.jar'`. Usually a missing dependency (Vault, PlaceholderAPI). |
| `Unknown key` warnings in the console | A config key this repo shipped is not recognised by your exact Paper/Purpur build. Harmless — Paper ignores unknown keys. Compare against a freshly generated config if the warning bothers you. |
| Boot takes 2+ minutes | `-XX:+AlwaysPreTouch` is touching 6.5 GB of pages. That is expected and deliberate — it moves the cost to boot instead of gameplay. |

---

## 12. Escalation path

1. `spark tps` + `spark ping` + `spark health`
2. `spark profiler --timeout 60` **while it is happening**
3. `logs/latest.log` — read the last 200 lines, not just the error
4. `dmesg | grep -i oom`
5. Remove the newest plugin. On 2 vCores, "I added a plugin and it got slow"
   is the correct diagnosis more often than not.
6. Drop `view-distance` by 1 and `spawn-limits.monsters` by 5. Both are
   reversible in one restart and both are the biggest levers you have.
