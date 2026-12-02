#!/usr/bin/env bash
# ============================================================================
#  CyberCraft - world pre-generation (Chunky)
#
#  THE most important maintenance task in this repository.
#
#  Chunk generation happens SYNCHRONOUSLY on the main thread. On 2 vCores,
#  generating one chunk costs 30-80 ms, i.e. 1.5-4 whole ticks. A single
#  player exploring into ungenerated terrain will drop the server to 5 TPS
#  for everyone.
#
#  Pre-generating every world out to its border means that during normal play
#  the server only ever LOADS chunks from disk - which is async, off-thread
#  and essentially free.
#
#  RUN THIS WHILE NOBODY IS ONLINE. It will saturate both cores for hours.
#
#  Usage:
#     ./pregenerate.sh              # all worlds, sequential
#     ./pregenerate.sh survival     # just the survival world
#     STOP:                         # ctrl-c, or in-game:  chunky cancel
#     RESUME:                       # Chunky saves progress; re-run to continue
# ============================================================================

set -euo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/.."

# Radius in BLOCKS. Must match the world borders set in setup/worlds-setup.txt.
SURVIVAL_RADIUS=5000
NETHER_RADIUS=2000
END_RADIUS=2000
LOBBY_RADIUS=300
ARENA_RADIUS=300

# Threads. 1 keeps the server responsive; use 2 ONLY during a maintenance
# window with zero players online.
THREADS="${CHUNKY_THREADS:-1}"

echo "CyberCraft pre-generation | threads=$THREADS"
echo "Run these IN THE SERVER CONSOLE (not here):"
echo

cat <<CMDS

# --- 0. Thread budget ------------------------------------------------------
chunky threads ${THREADS}

# --- 1. Cyber-Survival (the big one: ~98,000 chunks) -----------------------
# This is the world that matters. Expect several hours on 2 vCores.
chunky world cyber_survival
chunky radius ${SURVIVAL_RADIUS}
chunky start
# wait for "Task stopped" / 100%, then:
chunky continue

# --- 2. Survival Nether ----------------------------------------------------
chunky world cyber_survival_nether
chunky radius ${NETHER_RADIUS}
chunky start

# --- 3. Survival End -------------------------------------------------------
chunky world cyber_survival_the_end
chunky radius ${END_RADIUS}
chunky start

# --- 3B. Elemental SMP + Nether + End --------------------------------------
chunky world elemental_smp
chunky radius 3500
chunky start

chunky world elemental_smp_nether
chunky radius 1500
chunky start

chunky world elemental_smp_the_end
chunky radius 1500
chunky start

# --- 4. Cyber-Lobby (void world - near-instant) ----------------------------
# Still worth doing: it forces every chunk to exist as an EMPTY region file
# so there is zero generation work at runtime.
chunky world world
chunky radius ${LOBBY_RADIUS}
chunky start

# --- 5. Arena worlds (void - near-instant) ---------------------------------
chunky world bedwars_arena1
chunky radius ${ARENA_RADIUS}
chunky start

chunky world skywars_arena1
chunky radius ${ARENA_RADIUS}
chunky start

chunky world duels_arena1
chunky radius ${ARENA_RADIUS}
chunky start

chunky world pvp_mace
chunky radius ${ARENA_RADIUS}
chunky start

chunky world pvp_spear
chunky radius ${ARENA_RADIUS}
chunky start

chunky world pvp_elytra
chunky radius 400
chunky start

# --- 6. VERIFY -------------------------------------------------------------
chunky progress          # every world should read 100%
chunky list              # confirm the worlds
spark tps               # confirm 20.0 TPS with players online

# --- 7. UNINSTALL CHUNKY ---------------------------------------------------
# Chunky has done its job. Remove the jar and restart. A pre-generation plugin
# that stays installed is a plugin whose listeners are still registered for
# nothing.

CMDS
