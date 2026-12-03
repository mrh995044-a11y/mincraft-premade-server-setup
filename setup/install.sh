#!/usr/bin/env bash
# ============================================================================
#  CyberCraft - install.sh
#
#  Lays out a complete CyberCraft server directory from this repository.
#
#  Usage:
#      ./setup/install.sh                    # -> ./cybercraft-server
#      ./setup/install.sh /opt/cybercraft    # explicit target
#      ./setup/install.sh /opt/cybercraft --skip-jar
#
#  It does NOT download anything except (optionally) the Purpur jar. Plugin
#  jars must be downloaded by you from their official pages - see
#  docs/02-PLUGIN-LIST.md for the exact list and links.
# ============================================================================
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/.." && pwd)"
TARGET="${1:-$REPO/cybercraft-server}"
SKIP_JAR="${2:-}"

# [EDIT] The exact Purpur build to fetch.
PURPUR_VERSION="${PURPUR_VERSION:-1.21.11}"
PURPUR_URL="https://api.purpurmc.org/v2/purpur/${PURPUR_VERSION}/latest/download"

echo "=================================================================="
echo " CyberCraft installer"
echo "   repo   : $REPO"
echo "   target : $TARGET"
echo "=================================================================="

mkdir -p "$TARGET"

# --- 1. Copy the server skeleton -------------------------------------------
echo "[1/5] Copying server skeleton..."
cp -a "$REPO/server/." "$TARGET/"

# --- 2. Purpur jar ----------------------------------------------------------
if [[ "$SKIP_JAR" == "--skip-jar" ]]; then
  echo "[2/5] --skip-jar: not downloading Purpur."
else
  if ls "$TARGET"/purpur-*.jar >/dev/null 2>&1 || [[ -f "$TARGET/purpur.jar" ]]; then
    echo "[2/5] A Purpur jar is already present - leaving it alone."
  else
    echo "[2/5] Downloading Purpur ${PURPUR_VERSION} ..."
    if command -v curl >/dev/null 2>&1; then
      curl -fL --retry 3 -o "$TARGET/purpur.jar" "$PURPUR_URL"
    else
      wget -O "$TARGET/purpur.jar" "$PURPUR_URL"
    fi
    echo "      -> $(du -h "$TARGET/purpur.jar" | cut -f1)"
  fi
fi

# --- 3. Make scripts executable --------------------------------------------
echo "[3/5] Setting permissions..."
chmod +x "$TARGET/start.sh" "$TARGET/start-safe.sh" 2>/dev/null || true
chmod +x "$REPO/setup/"*.sh 2>/dev/null || true

# --- 4. Reminder about the plugin jars -------------------------------------
mkdir -p "$TARGET/plugins"
echo "[4/5] Plugin jars go in: $TARGET/plugins/"
echo "      See docs/02-PLUGIN-LIST.md for the exact list (30 plugin jars)."

# --- 5. Next steps ----------------------------------------------------------
cat <<NEXT

==================================================================
 Install complete -> $TARGET

 NEXT STEPS (in order - do not skip any):

   1. Drop the plugin jars into $TARGET/plugins/
      (docs/02-PLUGIN-LIST.md)

   2. First boot - generates the world folders and plugin configs:
         cd $TARGET && ./start.sh
      Stop it again as soon as you see "Done (X.XXXs)!".

   3. Copy the staged per-world Paper configs into the world folders:
         $REPO/setup/apply-per-world-configs.sh $TARGET

   4. Start the server again and paste these into the CONSOLE, in order:
         $REPO/setup/worlds-setup.txt        (create the 13 worlds)
         $REPO/setup/luckperms-setup.txt     (8 ranks + permissions)
         $REPO/setup/placeholderapi-setup.txt
         $REPO/setup/worldguard-setup.txt    (stand in position first)
         $REPO/setup/lobby-npcs.txt          (stand in position first)
         $REPO/setup/pvp-modes-setup.txt     (Mace/Spear/Elytra FFA + 1v1 Duels)
         $REPO/setup/elemental-smp-setup.txt (Elemental SMP isolation & spawn)
         $REPO/setup/minigames-setup.txt     (checklist, do it in-game)

   5. Pre-generate the worlds with NOBODY online:
         read $REPO/setup/pregenerate.sh   (prints the chunky commands)

   6. Set up backups:
         crontab -e
         0 */6 * * * $TARGET/../setup/backup.sh >> $TARGET/backups/cron.log 2>&1

==================================================================
NEXT
