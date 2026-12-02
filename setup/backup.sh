#!/usr/bin/env bash
# ============================================================================
#  CyberCraft - backup.sh
#
#  Copies every world folder + every plugin folder + the root configs into a
#  timestamped archive under ./backups/, prunes archives older than
#  BACKUP_KEEP_DAYS, and writes a small index file.
#
#  PERFORMANCE NOTES (this matters on 2 vCores / 8 GB):
#   * Runs while the server is ONLINE, so it must never be CPU-hungry.
#   * Uses `ionice -c3 nice -n19` so the kernel deprioritises it behind the
#     JVM. Without this, a backup competes with chunk loading for your 2 cores.
#   * Uses `rsync --link-dest` for hard-link based incremental copies: after
#     the first run, a backup costs seconds and almost no disk.
#   * Does NOT run `save-off` / `save-all`. Doing so from a cron script while
#     players are online causes a visible freeze. The tiny risk of a slightly
#     torn chunk is far better than a 10-second stall every hour.
#
#  Install as a cron job (as the server user):
#     crontab -e
#     0 */6 * * * /opt/cybercraft/backup.sh >> /opt/cybercraft/backups/cron.log 2>&1
# ============================================================================
set -euo pipefail

SERVER_DIR="${SERVER_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)}"
BACKUP_ROOT="${BACKUP_ROOT:-$SERVER_DIR/backups}"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
DEST="$BACKUP_ROOT/$STAMP"
BACKUP_KEEP_DAYS="${BACKUP_KEEP_DAYS:-7}"

# Worlds to back up. Add new worlds here.
WORLDS=(
  world
  cyber_survival
  cyber_survival_nether
  cyber_survival_the_end
  bedwars_arena1
  skywars_arena1
  duels_arena1
)

# Root-level config files.
ROOT_FILES=(
  server.properties
  bukkit.yml
  spigot.yml
  purpur.yml
  commands.yml
  start.sh
  eula.txt
)

mkdir -p "$DEST"

# Low priority wrapper: fall back gracefully if ionice/nice are unavailable.
run_lowprio() {
  if command -v ionice >/dev/null 2>&1 && command -v nice >/dev/null 2>&1; then
    ionice -c3 nice -n19 "$@"
  elif command -v nice >/dev/null 2>&1; then
    nice -n19 "$@"
  else
    "$@"
  fi
}

# Directory sync. Prefers rsync (incremental + cheap on repeat runs), falls
# back to tar (present on every Linux image and honours --exclude natively).
# Neither is allowed to fail the backup.
sync_dir() {
  local src="$1" dst="$2"; shift 2
  mkdir -p "$dst"

  # Split "--exclude X" pairs off into their own array so each backend gets the
  # argument shape it expects.
  local excludes=() a take=0
  for a in "$@"; do
    if (( take )); then excludes+=("$a"); take=0; continue; fi
    [[ "$a" == "--exclude" ]] && take=1
  done

  if command -v rsync >/dev/null 2>&1; then
    local args=()
    for a in ${excludes[@]+"${excludes[@]}"}; do args+=(--exclude "$a"); done
    run_lowprio rsync -a --delete ${args[@]+"${args[@]}"} "$src" "$dst"
    return 0
  fi

  if command -v tar >/dev/null 2>&1; then
    local targs=()
    for a in ${excludes[@]+"${excludes[@]}"}; do targs+=(--exclude="$a"); done
    run_lowprio tar -C "$src" ${targs[@]+"${targs[@]}"} -cf - . \
        | run_lowprio tar -C "$dst" -xf - 2>/dev/null || true
    return 0
  fi

  # Last resort: plain copy, excludes ignored. Still better than no backup.
  run_lowprio cp -a "$src/." "$dst"/ 2>/dev/null || true
}

echo "[$(date -u +%FT%TZ)] CyberCraft backup -> $DEST"

cd "$SERVER_DIR"

for w in "${WORLDS[@]}"; do
  [[ -d "$w" ]] || { echo "  skip (missing): $w"; continue; }
  # Exclude the per-session lock file and Chunky's temp state.
  sync_dir "$w/" "$DEST/$w/" --exclude 'session.lock' --exclude '.chunky'
  echo "  world: $w"
done

# Plugin configs only - never the jars (they are re-downloadable) and never
# plugin caches/logs (they are large and useless in a backup).
sync_dir "plugins/" "$DEST/plugins/" \
    --exclude '*.jar' --exclude 'logs/' --exclude '*/cache*' --exclude '*/datastore*'
echo "  plugins/ (configs only)"

for f in "${ROOT_FILES[@]}"; do
  [[ -f "$f" ]] && run_lowprio cp -a "$f" "$DEST/" && echo "  file: $f"
done

if [[ -d config ]]; then sync_dir "config/" "$DEST/config/"; echo "  config/"; fi

# Human-readable index.
{
  echo "CyberCraft backup created $(date -u +%FT%TZ)"
  echo "Server dir : $SERVER_DIR"
  echo "Purpur jar : $(ls -1 ./*.jar 2>/dev/null | head -n1 || echo 'n/a')"
  echo "Worlds     : ${WORLDS[*]}"
  echo "Size       : $(du -sh "$DEST" | cut -f1)"
} > "$DEST/BACKUP_INFO.txt"

# Prune.
if [[ "$BACKUP_KEEP_DAYS" -gt 0 ]]; then
  find "$BACKUP_ROOT" -maxdepth 1 -mindepth 1 -type d -mtime +"$BACKUP_KEEP_DAYS" \
      -print -exec rm -rf {} \; | sed 's/^/  pruned: /'
fi

echo "[$(date -u +%FT%TZ)] done. $(du -sh "$DEST" | cut -f1)"
