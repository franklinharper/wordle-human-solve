#!/usr/bin/env bash
# The project's full gate, as declared in shared.lock: the
# full check (tests, detekt, spotless) via the build entry
# point. Run by scripts/push.sh before a push and by the
# shared-files publish gate when this project is a downstream
# dependent.
set -euo pipefail
cd "$(dirname "$0")/.."
scripts/check-logging.sh
scripts/build.sh check
