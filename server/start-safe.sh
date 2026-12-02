#!/usr/bin/env bash
# ============================================================================
#  CyberCraft - start-safe.sh   (the 6 GB fallback profile)
#
#  Use this instead of start.sh if:
#    * `dmesg | grep -i oom` shows the kernel OOM-killer has targeted java
#    * you also run a database (MySQL/MariaDB) or a web panel on this box
#    * your host advertises 8 GB but hands you less (some panels do)
#
#  It is identical to start.sh apart from the heap size. On a 2 vCore machine
#  this workload is CPU-bound, so the extra 500 MB buys you almost nothing -
#  a safety margin buys you uptime.
# ============================================================================
set -euo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export CYBERCRAFT_HEAP="6000M"
exec ./start.sh "${1:-}"
