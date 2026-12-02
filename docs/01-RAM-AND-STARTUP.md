# 01 — RAM Allocation Plan & Startup Command

**Target hardware:** 8 GB RAM, 2 vCores (200% CPU)
**Server software:** Purpur 1.21.11 (Java 21)
**Heap:** 6.5 GB (`-Xms6500M -Xmx6500M`)

---

## 1. The exact RAM budget

This is where every megabyte of your 8192 MB goes. The heap is the easy part;
the other 1.7 GB is what people forget, and forgetting it is why "I set
`-Xmx7G` on an 8 GB box" servers die at 3 AM.

| Bucket | Size | Notes |
|---|---:|---|
| **JVM heap** (`-Xms`/`-Xmx`) | **6500 MB** | Chunks, entities, plugin data, player data. This is the number you control. |
| Metaspace | ~180 MB | Plugin classes + their dependencies. Grows with plugin count. |
| Code cache | up to 240 MB | JIT-compiled bytecode. Capped by `-XX:ReservedCodeCacheSize=240M`. |
| G1 GC structures | ~200 MB | Card table, remembered sets (RSet), region metadata. Scales with heap size — roughly 3% of heap. |
| Thread stacks | ~120 MB | ~40 threads × 1–3 MB *reserved* (most never touched). Netty (4), chunk IO (1), chunk workers (1), GC (3), watchdog (1), scheduler pools… |
| Direct / network buffers | ~150 MB | netty's pooled byte buffers + chunk compression buffers. Grows with player count. |
| **JVM total** | **≈ 7390 MB** | |
| **Left for the OS + page cache** | **≈ 800 MB** | Kernel, the region-file page cache (this is what makes chunk *loading* fast), SSH, cron, any monitoring agent. |

**Why 6.5 GB and not more:** the ~800 MB OS headroom is not spare capacity —
it is the page cache. Every chunk the server reads comes from an `.mca` region
file; if the kernel can keep those files cached, chunk loads are memory-speed
instead of disk-speed. Eat that cache with a bigger heap and you trade a
theoretical RAM surplus for slower chunk loading, which on a 2-core box shows
up immediately as join lag.

**Why 6.5 GB and not less:** with view-distance 6 / simulation-distance 4 and
the entity caps in this repo, 6.5 GB comfortably holds ~40 players across all
seven worlds plus the pre-generated survival region cache. The workload is
**CPU-bound, not heap-bound** — which is also why the 6 GB fallback profile
below costs you almost nothing.

---

## 2. The startup command

Linux (`server/start.sh`):

```bash
java -Xms6500M -Xmx6500M \
  -XX:+UseG1GC \
  -XX:+ParallelRefProcEnabled \
  -XX:MaxGCPauseMillis=200 \
  -XX:+UnlockExperimentalVMOptions \
  -XX:+DisableExplicitGC \
  -XX:+AlwaysPreTouch \
  -XX:G1NewSizePercent=30 \
  -XX:G1MaxNewSizePercent=40 \
  -XX:G1HeapRegionSize=8M \
  -XX:G1ReservePercent=20 \
  -XX:G1HeapWastePercent=5 \
  -XX:G1MixedGCCountTarget=4 \
  -XX:InitiatingHeapOccupancyPercent=15 \
  -XX:G1MixedGCLiveThresholdPercent=90 \
  -XX:G1RSetUpdatingPauseTimePercent=5 \
  -XX:SurvivorRatio=32 \
  -XX:+PerfDisableSharedMem \
  -XX:MaxTenuringThreshold=1 \
  -XX:ReservedCodeCacheSize=240M \
  -XX:-UsePerfData \
  -Dusing.aikars.flags=https://mcflags.emc.gs \
  -Daikars.new.flags=true \
  -Dfile.encoding=UTF-8 \
  -Duser.timezone=UTC \
  -jar purpur.jar --nogui
```

Windows: `server/start.bat` (identical flags, `^` line continuations).

### What each flag actually does

| Flag | Why it is here |
|---|---|
| `-Xms6500M -Xmx6500M` | **Equal.** Removing the resize path means the JVM never has to grow or shrink the heap mid-game, which removes a whole class of "random 400 ms stall" reports. |
| `+UseG1GC` | Region-based collector. The only sensible choice for a >4 GB heap on 2 cores. ZGC/Shenandoah need more cores to pay off. |
| `+ParallelRefProcEnabled` | Reference processing (soft/weak/phantom refs — heavily used by Bukkit's weak caches) runs in parallel with the GC pause work instead of serially inside it. |
| `MaxGCPauseMillis=200` | The G1 *target*. 200 ms is 4 ticks — the longest stall a player can feel but not interpret as "the server died". |
| `+UnlockExperimentalVMOptions` | Required to set `G1NewSizePercent` / `G1MaxNewSizePercent`. |
| `+DisableExplicitGC` | **Important.** A plugin calling `System.gc()` would otherwise trigger a full stop-the-world collection of a 6.5 GB heap — a multi-second freeze. This makes those calls no-ops. |
| `+AlwaysPreTouch` | Commits and writes to every heap page **at boot** instead of lazily. Without it, the first time your heap grows into new pages you take a page-fault storm during gameplay. Costs a slower startup; buys a stable runtime. |
| `G1NewSizePercent=30` / `G1MaxNewSizePercent=40` | Young generation is held at 30–40 % of the heap (~2–2.6 GB). Minecraft allocates enormous numbers of short-lived objects (packets, block positions, item stacks); a big eden means they die there and never touch old gen. |
| `G1HeapRegionSize=8M` | 8 MB regions are correct for heaps under ~16 GB. At 6.5 GB that gives 812 regions — enough granularity for G1 to pick small, cheap collection sets. |
| `G1ReservePercent=20` | Reserves 20 % of the heap as free space so G1 always has somewhere to evacuate live objects. Without this you get **to-space exhaustion**, which manifests as a 3–8 second "Full GC" freeze followed by `GC overhead limit exceeded` and a crash. |
| `G1HeapWastePercent=5` | How much garbage G1 will tolerate in a region before it stops collecting it. 5 % (down from the 10 % default) makes mixed collections slightly more eager and keeps old gen lean. |
| `G1MixedGCCountTarget=4` | Spread the mixed-collection work over at most 4 cycles. Keeps each pause short. |
| `InitiatingHeapOccupancyPercent=15` | **The counter-intuitive one.** Start concurrent marking when the heap is only 15 % occupied (the default is 45 %). Starting early means the concurrent marking threads have plenty of time to finish before old gen fills, so you get many small, cheap mixed collections instead of rare, huge, catastrophic ones. On 2 cores this is the difference between "never noticed a GC" and "server froze for 6 seconds". |
| `G1MixedGCLiveThresholdPercent=90` | A region is only a mixed-GC candidate if it is under 90 % live. Keeps G1 from collecting regions that are almost entirely survivors (which would just move them again). |
| `G1RSetUpdatingPauseTimePercent=5` | Spend at most 5 % of the pause updating the remembered set; do the rest concurrently. Directly shortens pauses. |
| `SurvivorRatio=32` | Tiny survivor spaces. Minecraft's old-gen churn means objects that survive one young collection are almost always either immortal or genuinely dead — there is no middle ground worth a big survivor space for. |
| `MaxTenuringThreshold=1` | Objects are promoted to old gen after **one** young collection instead of the default 15. Combined with `SurvivorRatio=32`, this keeps copying work to an absolute minimum. |
| `+PerfDisableSharedMem` | Stops the JVM writing `hsperfdata` to `/tmp`. On a small VPS `/tmp` is often a tmpfs carved out of your RAM — this flag stops the JVM silently eating into your OS headroom. |
| `ReservedCodeCacheSize=240M` | Enough JIT cache for Purpur + 22 plugins. Default is 48 MB on some JVMs, which throttles JIT compilation. |
| `-UsePerfData` | No `perfdata` mmap file at all. One fewer file, one fewer syscall path. |
| `-Dfile.encoding=UTF-8` | Ensures UTF-8 everywhere. Without it, non-ASCII chat/player names can be mangled depending on the host locale. |
| `-Duser.timezone=UTC` | Deterministic timestamps in logs and plugin date placeholders regardless of the VPS timezone. |

### Flags deliberately **not** set

| Not set | Why |
|---|---|
| `-XX:ParallelGCThreads` / `-XX:ConcGCThreads` | On 2 vCores G1 derives `ParallelGCThreads=2`, `ConcGCThreads=1`, which is exactly right. Hard-coding a value is a common way to make GC *worse* because the derivation accounts for the actual CPU count. |
| `-XX:+UseStringDeduplication` | Saves a little RAM in exchange for a background dedup thread competing for your 2 cores. Not in Aikar's flags for a reason. |
| `-XX:+UseCompressedOops` | Already enabled by default at this heap size (it auto-disables above ~32 GB). |
| `-XX:TieredStopAtLevel=1` | Sometimes recommended for "faster startup". It disables C2 optimisation and makes the server **permanently slower** at runtime. Never use on a production server. |
| `-Xss` / `-XX:ThreadStackSize` | Bukkit plugin thread stacks are fine at the default 1 MB. |
| `-noverify` / `-XX:-BytecodeVerificationRemote` | Removes class verification. Marginal startup gain, real security and correctness cost. |

---

## 3. The 6 GB fallback profile

`server/start-safe.sh` runs the identical flags with a 6000 MB heap. Switch to
it if **any** of these are true:

- `dmesg | grep -i oom` has ever shown the kernel killing `java`
- You also run MySQL/MariaDB, a Pterodactyl/wings agent, or a web panel on the
  same box (each of those eats 300–800 MB)
- Your provider's panel reports less than 8192 MB usable
- `/spark health` shows heap usage pegged at 95 %+ after a Full GC

**Expected performance impact of 6 GB vs 6.5 GB: essentially zero.** This
workload is limited by the 2 cores, not by heap. The extra 500 MB buys a
slightly longer interval between mixed GCs — worth far less than the safety
margin.

Override without editing either script:

```bash
CYBERCRAFT_HEAP=6000M ./start.sh
```

---

## 4. Verifying the plan

Boot the server, let it settle for 10 minutes with players on, then:

```
spark health
```

You want to see:

- **Memory used** comfortably under 5 GB of the 6.5 GB max
- **GC pauses** averaging under 100 ms, with no Full GCs at all
- If you *do* see Full GCs, the heap is not the problem — a plugin is holding
  a reference. Run `spark heapsummary` and look for the biggest retained set.

```
spark gcmonitor
```

Watch live for a few minutes. Every line should be a `Pause Young (Normal)`.
Any `Pause Full` line is a red flag — check `docs/07-TROUBLESHOOTING.md`.

From the host (not the server console):

```bash
ps -o rss,vsz,cmd -p "$(pgrep -f purpur.jar)"
```

RSS should sit around **7.2–7.5 GB**. That is the whole process including
metaspace, code cache and buffers — exactly the ~7390 MB in the table above.
If RSS is above 7.7 GB, drop to the 6 GB profile.

---

## 5. Java version

Purpur 1.21.x requires **Java 21 or newer**. `start.sh` checks this and
refuses to boot on anything older.

Recommended: a headless JDK, not a JRE, so you get `jcmd` and `jstack` for
diagnostics:

```bash
# Debian / Ubuntu
sudo apt install openjdk-21-jdk-headless

# RHEL / Rocky / Alma
sudo dnf install java-21-openjdk-headless
```

Avoid Java 25+ unless your plugins explicitly support it — some older plugins
still use reflection paths that break on brand-new JVM versions.

---

## 6. Running as a service

`setup/cybercraft.service` is a hardened systemd unit with `MemoryMax=7800M`
set deliberately **below** your 8192 MB. That means if something ever leaks,
the kernel OOM-killer takes out *this unit* (cleanly, with a log line, followed
by an automatic restart) instead of silently eating the machine and taking
your SSH session with it.

```bash
sudo cp setup/cybercraft.service /etc/systemd/system/cybercraft.service
sudo systemctl daemon-reload
sudo systemctl enable --now cybercraft
journalctl -u cybercraft -f
```

If you use systemd, set `spigot.yml -> settings.restart-on-crash: false`
because `Restart=always` already does that job without forking a second JVM.
