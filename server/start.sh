#!/usr/bin/env bash
# ============================================================================
#  CyberCraft - start.sh
#  Purpur 1.21.11 | Aikar's Flags | 6.5 GB heap on an 8 GB / 2 vCore box
#
#  Usage:   ./start.sh              (uses ./purpur.jar or the newest *.jar)
#           ./start.sh myjar.jar    (explicit jar)
#
#  Also referenced by spigot.yml -> settings.restart-script, so Purpur's
#  crash-restart will re-run this file automatically.
# ============================================================================

set -euo pipefail

# --- locate the server directory (wherever this script lives) --------------
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# --- pick the server jar ----------------------------------------------------
JAR="${1:-}"
if [[ -z "$JAR" ]]; then
  if [[ -f "purpur.jar" ]]; then
    JAR="purpur.jar"
  else
    # newest jar in the folder, ignoring plugin/backups subfolders
    JAR="$(ls -1t ./*.jar 2>/dev/null | head -n1 || true)"
  fi
fi
if [[ -z "$JAR" || ! -f "$JAR" ]]; then
  echo "[CyberCraft] ERROR: no server jar found."
  echo "             Download Purpur 1.21.11 and save it as ./purpur.jar"
  echo "             https://purpurmc.org/downloads"
  exit 1
fi

# --- Java sanity check (Purpur 1.21.x needs Java 21) ------------------------
if ! command -v java >/dev/null 2>&1; then
  echo "[CyberCraft] ERROR: 'java' is not on PATH. Install a Java 21 JDK."
  exit 1
fi
JAVA_MAJOR="$(java -version 2>&1 | head -n1 | sed -E 's/.*"([0-9]+)(\.([0-9]+))?.*/\1/')"
if [[ "$JAVA_MAJOR" -lt 21 ]]; then
  echo "[CyberCraft] ERROR: Java $JAVA_MAJOR detected. Purpur 1.21.x requires Java 21 or newer."
  exit 1
fi

# --- RAM budget -------------------------------------------------------------
#   Total RAM ............ 8192 MB
#   JVM heap (-Xmx) ...... 6500 MB   <- the number you asked for
#   Metaspace ............  ~200 MB  (grows as plugins load classes)
#   Code cache ...........   240 MB  (ReservedCodeCacheSize)
#   GC structures ........  ~200 MB  (G1 card table, RSet, remembered sets)
#   Thread stacks ........   ~120 MB  (~40 threads x 3 MB, most unused)
#   Direct/network bufs .   ~150 MB  (netty + chunk compression buffers)
#   ----------------------------------------
#   JVM total ............ ~7410 MB
#   OS + page cache ......  ~780 MB   <- your safety margin
#
# That margin is thin. If you see the kernel OOM-killer take out the JVM
# (dmesg | grep -i oom), drop to the 6 GB profile in start-safe.sh - it costs
# you almost nothing in performance because this workload is CPU-bound, not
# heap-bound.
# Override without editing the file:  CYBERCRAFT_HEAP=6000M ./start.sh
HEAP="${CYBERCRAFT_HEAP:-6500M}"

# --- Aikar's Flags ----------------------------------------------------------
# Reference: https://mcflags.emc.gs  (do not "improve" these; they are the
# result of years of measured tuning for Minecraft's specific allocation
# pattern: huge numbers of short-lived objects plus a large long-lived set).
#
#   MaxGCPauseMillis=200            target a 200ms worst-case pause
#   G1NewSizePercent=30/40          young gen is 30-40% of heap (Minecraft
#                                   needs a big young gen; most objects die
#                                   young, so a bigger eden = fewer GCs)
#   G1HeapRegionSize=8M             8 MB regions are correct for <16 GB heaps
#   G1ReservePercent=20             keep 20% headroom to avoid to-space
#                                   exhaustion (the classic "GC overhead limit
#                                   exceeded" crash)
#   InitiatingHeapOccupancyPercent=15
#                                   start concurrent marking very early.
#                                   Counter-intuitive but essential: it makes
#                                   mixed collections small and frequent
#                                   instead of huge and rare.
#   MaxTenuringThreshold=1          objects are promoted after one young GC.
#                                   Minecraft's old-gen churn makes the
#                                   default (15) actively harmful.
#   SurvivorRatio=32                tiny survivor spaces, same reasoning.
#   +DisableExplicitGC              plugins that call System.gc() can no
#                                   longer force a full stop-the-world pause.
#   +AlwaysPreTouch                 commit and touch the whole heap at boot.
#                                   Prevents the page-fault storm that would
#                                   otherwise happen during the first busy hour.
#   +PerfDisableSharedMem           /tmp is often small on a VPS; this stops
#                                   the JVM from writing perfdata there.
#   +ParallelRefProcEnabled         reference processing in parallel.
#
# On 2 vCores: G1 derives ParallelGCThreads=2 and ConcGCThreads=1 from the
# core count. Do NOT set them by hand - a wrong value here is worse than the
# default.
AIKARS_FLAGS=(
  -XX:+UseG1GC
  -XX:+ParallelRefProcEnabled
  -XX:MaxGCPauseMillis=200
  -XX:+UnlockExperimentalVMOptions
  -XX:+DisableExplicitGC
  -XX:+AlwaysPreTouch
  -XX:G1NewSizePercent=30
  -XX:G1MaxNewSizePercent=40
  -XX:G1HeapRegionSize=8M
  -XX:G1ReservePercent=20
  -XX:G1HeapWastePercent=5
  -XX:G1MixedGCCountTarget=4
  -XX:InitiatingHeapOccupancyPercent=15
  -XX:G1MixedGCLiveThresholdPercent=90
  -XX:G1RSetUpdatingPauseTimePercent=5
  -XX:SurvivorRatio=32
  -XX:+PerfDisableSharedMem
  -XX:MaxTenuringThreshold=1
  -XX:ReservedCodeCacheSize=240M
  -XX:-UsePerfData
  -Dusing.aikars.flags=https://mcflags.emc.gs
  -Daikars.new.flags=true
  -Dfile.encoding=UTF-8
  -Duser.timezone=UTC
)

# --- boot -------------------------------------------------------------------
echo "=================================================================="
echo " CyberCraft  |  $JAR"
echo " Java ${JAVA_MAJOR}  |  heap ${HEAP} of 8192 MB  |  $(nproc) vCores"
echo "=================================================================="

exec java \
  -Xms"${HEAP}" -Xmx"${HEAP}" \
  "${AIKARS_FLAGS[@]}" \
  -jar "${JAR}" \
  --nogui
