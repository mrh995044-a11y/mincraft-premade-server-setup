#!/usr/bin/env bash
# ============================================================================
#  CyberCraft - Official Plugin & Server Downloader (Linux / macOS / WSL)
#
#  Usage:
#    ./setup/download-plugins.sh [server_dir] [--no-temp] [--skip-purpur]
# ============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if ! command -v python3 >/dev/null 2>&1; then
    echo "ERROR: python3 is required. On Windows without Python, run setup/download-plugins.ps1 instead." >&2
    exit 1
fi

exec python3 "$SCRIPT_DIR/download-plugins.py" "$@"
