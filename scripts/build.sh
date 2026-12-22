#!/usr/bin/env bash
# Build entry point: sync the shared-files clone
# (scripts/shared-files.sh), run Gradle with the given tasks, and
# after a successful run that included the full gate or an
# assemble, record the resolved shared-files release in
# shared.lock.
#
# Usage: scripts/build.sh check
#
# SHARED_FILES_PIN=<sha> (used by the shared-files publish gate)
# checks the candidate commit out in the clone instead of the
# newest release; SHARED_FILES_NO_LOCK=1 skips the lock write —
# a candidate is not a release until its tag exists.
set -euo pipefail
cd "$(dirname "$0")/.."

source scripts/shared-files.sh
shared_files_sync

shared_files_gradle --console=plain "$@"

# Record the release when the run included the full gate or an
# assemble. Match on each argument's task-name segment (the part
# after the last ':'), so :app:check and check mean the same
# thing — matching the raw argument string for " check " misses
# every project-qualified task name.
full_gate=0
for arg in "$@"; do
  case "${arg##*:}" in
    check|assemble*|bundle*) full_gate=1 ;;
  esac
done
if [ "$full_gate" = 1 ] && [ -z "${SHARED_FILES_NO_LOCK:-}" ]; then
  shared_files_lock_write
fi
