#!/usr/bin/env bash
# ============================================================================
#  CyberCraft - apply-per-world-configs.sh
#
#  Paper keeps three config files:
#     config/paper-global.yml            -> server-wide
#     config/paper-world-defaults.yml    -> defaults for every world
#     <worldfolder>/paper-world.yml      -> per-world OVERRIDES
#
#  The per-world files cannot live in the repo at their final path because
#  the world folders do not exist until the server has created them. So they
#  are staged in server/per-world/<worldname>/paper-world.yml and this script
#  copies them into place.
#
#  Run this AFTER the first boot and AFTER setup/worlds-setup.txt has created
#  all thirteen worlds, then RESTART the server.
#
#  Usage:  ./setup/apply-per-world-configs.sh [server-dir]
# ============================================================================
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SERVER_DIR="${1:-$HERE/../server}"

if [[ ! -d "$SERVER_DIR/per-world" ]]; then
  echo "ERROR: $SERVER_DIR/per-world not found." >&2
  exit 1
fi

applied=0
skipped=0

for staged in "$SERVER_DIR"/per-world/*/; do
  world="$(basename "$staged")"
  src="$staged/paper-world.yml"
  [[ -f "$src" ]] || continue

  target_dir="$SERVER_DIR/$world"
  if [[ ! -d "$target_dir" ]]; then
    echo "  SKIP  $world  (world folder does not exist yet - create the world first)"
    skipped=$((skipped + 1))
    continue
  fi

  # Back up any existing override so a re-run is non-destructive.
  if [[ -f "$target_dir/paper-world.yml" ]]; then
    cp -a "$target_dir/paper-world.yml" "$target_dir/paper-world.yml.bak.$(date +%s)"
  fi
  cp "$src" "$target_dir/paper-world.yml"
  echo "  APPLY $world  -> $target_dir/paper-world.yml"
  applied=$((applied + 1))
done

echo
echo "Applied: $applied   Skipped: $skipped"
echo "Now RESTART the server (or run:  paper reload  ) for these to take effect."
[[ "$skipped" -eq 0 ]] || echo "Skipped worlds: create them with setup/worlds-setup.txt, then re-run this script."
