# shared-files.sh — this project's half of the shared-files
# contract (see the shared-files repo's README). Sourced by
# scripts/build.sh and scripts/deliver.sh; also runnable directly:
#
#   scripts/shared-files.sh sync   # sync the clone (below)
#   scripts/shared-files.sh lock   # record the resolved release
#
# shared_files_sync makes the clone at ../shared-files (beside
# settings.gradle) reflect the release the build should use:
#   - SHARED_FILES_PIN set (the shared-files publish gate): fetch
#     and check out the pinned commit exactly. Any failure is
#     fatal — a gate must test the candidate, not something near
#     it, and a candidate is not recorded in the lock.
#   - Otherwise: clone if missing (a failed clone is fatal and
#     names the manual command); fetch with a short timeout and
#     check out the newest release tag. If the fetch fails
#     (offline), build against the clone as it stands and say so
#     loudly — the version may be stale.
#
# shared_files_lock_write records the clone's resolved release in
# ../shared.lock (the resolved-tag / resolved-commit lines only;
# the items: and gate: declarations are maintained by hand).

SHARED_FILES_ORIGIN="https://github.com/franklinharper/shared-files.git"
SHARED_FILES_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/shared-files"
SHARED_LOCK_FILE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/shared.lock"

# Diagnostics go through log() (AGENTS.md "Logging": every
# diagnostic line carries its own UTC timestamp in the declared
# format). A caller's log() wins when this file is sourced by a
# script that defines one (run.sh does); standalone, or sourced by
# a script without one, this fallback supplies the same format.
# The stdout notices (synced / pinned / recorded) and the
# parseable resolved-* output are not diagnostics and stay plain.
if ! declare -F log >/dev/null 2>&1; then
  log() {
    local ts line
    ts="$(date -u +%FT%TZ)"
    while IFS= read -r line; do
      printf '%s %s\n' "$ts" "$line"
    done <<< "$*"
  }
fi

_shared_files_fetch() {
  if command -v timeout >/dev/null 2>&1; then
    timeout 20 git -C "$SHARED_FILES_DIR" fetch --quiet --tags origin
  else
    git -C "$SHARED_FILES_DIR" fetch --quiet --tags origin
  fi
}

_shared_files_describe() {
  git -C "$SHARED_FILES_DIR" describe --tags --exact-match 2>/dev/null \
    || git -C "$SHARED_FILES_DIR" rev-parse --short HEAD
}

shared_files_sync() {
  if [ -n "${SHARED_FILES_PIN:-}" ]; then
    if [ ! -d "$SHARED_FILES_DIR/.git" ]; then
      git clone --quiet "$SHARED_FILES_ORIGIN" "$SHARED_FILES_DIR" || {
        log "shared-files: cannot clone $SHARED_FILES_ORIGIN for the pinned gate build" >&2
        return 1
      }
    fi
    git -C "$SHARED_FILES_DIR" fetch --quiet --tags origin || {
      log "shared-files: cannot fetch origin for the pinned gate build" >&2
      return 1
    }
    git -C "$SHARED_FILES_DIR" checkout --quiet "$SHARED_FILES_PIN" || {
      log "shared-files: cannot check out pinned commit $SHARED_FILES_PIN" >&2
      return 1
    }
    # log-allow: stdout progress notice, not a diagnostic line.
    echo "shared-files: pinned at $SHARED_FILES_PIN (gate build; not recorded in shared.lock)"
    return 0
  fi

  if [ ! -d "$SHARED_FILES_DIR/.git" ]; then
    # log-allow: stdout progress notice, not a diagnostic line.
    echo "shared-files: cloning $SHARED_FILES_ORIGIN into shared-files/"
    git clone --quiet "$SHARED_FILES_ORIGIN" "$SHARED_FILES_DIR" || {
      log "shared-files: clone failed. Clone it manually:
  git clone $SHARED_FILES_ORIGIN shared-files" >&2
      return 1
    }
  fi

  if _shared_files_fetch; then
    local tag
    tag=$(git -C "$SHARED_FILES_DIR" tag --list 'v[0-9]*' --sort=-version:refname | head -n 1)
    if [ -z "$tag" ]; then
      log "shared-files: the clone has no release tags — cannot sync" >&2
      return 1
    fi
    git -C "$SHARED_FILES_DIR" checkout --quiet "$tag"
    # log-allow: stdout progress notice, not a diagnostic line.
    echo "shared-files: synced to $tag ($(git -C "$SHARED_FILES_DIR" rev-parse --short HEAD))"
  else
    log "shared-files: WARNING: fetch failed (offline?) — building against the clone
shared-files: as it stands: $(_shared_files_describe). This version may be stale." >&2
  fi
}

shared_files_lock_write() {
  if [ ! -f "$SHARED_LOCK_FILE" ]; then
    log "shared-files: $SHARED_LOCK_FILE is missing — the lock is a tracked
declaration file; restore it before building." >&2
    return 1
  fi
  local tag sha
  tag=$(git -C "$SHARED_FILES_DIR" describe --tags --exact-match 2>/dev/null || echo "none")
  sha=$(git -C "$SHARED_FILES_DIR" rev-parse HEAD)
  # log-allow: the resolved-* lines are the lock file's content,
  # written to that file — parseable output, not log lines.
  {
    grep -v -E '^resolved-(tag|commit):' "$SHARED_LOCK_FILE" || true
    echo "resolved-tag: $tag"
    echo "resolved-commit: $sha"
  } > "$SHARED_LOCK_FILE.tmp"
  mv "$SHARED_LOCK_FILE.tmp" "$SHARED_LOCK_FILE"
  # log-allow: stdout progress notice, not a diagnostic line.
  echo "shared-files: shared.lock now records $tag ($sha)"
}

if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  set -euo pipefail
  case "${1:-}" in
    sync) shared_files_sync ;;
    lock) shared_files_lock_write ;;
    *) log "usage: $0 sync|lock" >&2; exit 2 ;;
  esac
fi
