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
#
# shared_files_gradle runs the project's Gradle wrapper under
# the sandbox build discipline (see its own comment below);
# build entry points call it in place of a bare ./gradlew.

SHARED_FILES_ORIGIN="git@github.com:franklinharper/shared-files.git"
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

# The Gradle home name for the consuming project: its root's path
# relative to the git toplevel, slugged with '-' (the repo root
# itself is just the repo's name) — wordle-human-solve,
# home-air-ops, cloudflare-usage-monitor-kotlin. Empty when the
# project is not in a git work tree.
_shared_files_gradle_home_name() {
  local root="${SHARED_FILES_PROJECT_ROOT:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)}"
  local top rel
  top="$(git -C "$root" rev-parse --show-toplevel 2>/dev/null)" || return 0
  rel="${root#"$top"}"
  rel="${rel#/}"
  if [ -n "$rel" ]; then
    # log-allow: the home name is the function's stdout return value.
    printf '%s-%s\n' "$(basename "$top")" "${rel//\//-}"
  else
    basename "$top"
  fi
}

# The number of Gradle builds that may run at once on this
# machine when the build semaphore is armed.
SHARED_FILES_BUILD_SLOTS=3

# Print a free build-slot file under $HOME/.build-semaphore,
# waiting until one frees. The directory's presence is what arms
# the semaphore — machines without it (the VPS, the owner's Mac)
# never wait. Probing a slot releases it again immediately; the
# caller's flock is the real hold, and a lost race just queues on
# that slot instead of the free one.
_shared_files_build_slot() {
  local dir="$HOME/.build-semaphore" i slot
  while true; do
    i=1
    while [ "$i" -le "$SHARED_FILES_BUILD_SLOTS" ]; do
      slot="$dir/slot$i"
      if flock -n "$slot" -c true 2>/dev/null; then
        # log-allow: the slot path is the function's stdout return value.
        printf '%s\n' "$slot"
        return 0
      fi
      i=$((i + 1))
    done
    sleep 2
  done
}

# shared_files_gradle — run the project's Gradle wrapper under
# the sandbox build discipline (Frank, 2026-12-22). In the
# sandbox, where a per-project Gradle home exists under $HOME
# (seeded once from the old cluster home), the build runs in
# that home: on its own resident daemon, serialized per home by
# flock so a concurrent build in the same home queues instead of
# timing out on the home's file-access journal, and capped
# machine-wide by the build semaphore (when armed) so parallel
# sessions' builds cannot pile onto the CPU at once. The build
# environment is derived here — the same derivation the projects'
# run.sh scripts perform — because a daemon's identity is its
# JVM + flags: a caller shell missing them forks a second,
# differently-spec'd daemon whose handshake fails on this
# sandbox. A pre-set GRADLE_USER_HOME naming one of the old
# shared homes is superseded by the project's own home (and the
# runner says so); any other pre-set home stands. Outside the
# sandbox layout (no per-project home under $HOME — the VPS, the
# owner's Mac) this is a plain ./gradlew: default home, the
# caller's environment, no locks.
shared_files_gradle() {
  local -a cmd=(./gradlew "$@")
  local name home
  name="$(_shared_files_gradle_home_name)"
  home="$HOME/.gradle-$name"
  # A pre-set GRADLE_USER_HOME naming one of the old shared homes
  # (the cluster homes, the pre-cluster home) is a habit, not a
  # choice: this project's own home supersedes it, and says so.
  # Any other pre-set home is a deliberate choice (a seeded
  # alternate, the owner's own setup) and stands.
  if [ -n "$name" ] && [ -d "$home" ] \
    && [ -n "${GRADLE_USER_HOME:-}" ] \
    && [ "$GRADLE_USER_HOME" != "$home" ]; then
    case "$GRADLE_USER_HOME" in
      "$HOME/.gradle"|"$HOME/.gradle-jvm"|"$HOME/.gradle-android"|"$HOME/.gradle-snacker")
        log "shared-files: GRADLE_USER_HOME was $GRADLE_USER_HOME (a shared home) — using this project's own home $home" >&2
        unset GRADLE_USER_HOME
        ;;
    esac
  fi
  if [ -z "${GRADLE_USER_HOME:-}" ]; then
    if [ -n "$name" ] && [ -d "$home" ]; then
      export GRADLE_USER_HOME="$home"
      if [ -d "$HOME/jdk-21" ]; then
        export JAVA_HOME="$HOME/jdk-21"
        export PATH="$JAVA_HOME/bin:$PATH"
      fi
      if [ -d "$HOME/Android/Sdk" ]; then
        export ANDROID_HOME="$HOME/Android/Sdk"
        export ANDROID_SDK_ROOT="$ANDROID_HOME"
      fi
      export JDK_JAVA_OPTIONS="-Djava.net.preferIPv4Stack=true"
      if [ -n "${https_proxy:-}" ]; then
        # Pure-shell proxy parse (the same splits as the run.sh
        # scripts): no interpreter in the build path, and no eval
        # of text generated from the credential-bearing URL. The
        # sandbox credential is alphanumeric, so the first-@ /
        # first-: splits are exact for the URL this sandbox
        # issues. A part the URL does not carry stays absent: a
        # split on a missing delimiter returns the whole string,
        # so the port flag is emitted only when the host part
        # contains ':' and the password flag only when the auth
        # part does. Residual forms fail loudly instead of being
        # misparsed: a path suffix is stripped, a present port
        # must be numeric, and a password with an empty user is
        # an error.
        local _rest _auth _hostport _user _pass _host _port
        _rest="${https_proxy#*://}"
        _rest="${_rest%%/*}"
        case "$_rest" in
          *@*)
            _auth="${_rest%%@*}"
            _hostport="${_rest##*@}"
            _user="${_auth%%:*}"
            case "$_auth" in
              *:*) _pass="${_auth#*:}" ;;
              *) _pass="" ;;
            esac
            ;;
          *)
            _hostport="$_rest"
            _auth=""
            _user=""
            _pass=""
            ;;
        esac
        if [ -z "$_user" ] && [ -n "$_pass" ]; then
          log "shared-files: proxy URL has a password but no user" >&2
          return 1
        fi
        _host="${_hostport%%:*}"
        JDK_JAVA_OPTIONS="$JDK_JAVA_OPTIONS -Dhttps.proxyHost=$_host -Dhttp.proxyHost=$_host"
        case "$_hostport" in
          *:*)
            _port="${_hostport##*:}"
            case "$_port" in
              ''|*[!0-9]*)
                log "shared-files: proxy port '$_port' is not numeric" >&2
                return 1
                ;;
            esac
            JDK_JAVA_OPTIONS="$JDK_JAVA_OPTIONS -Dhttps.proxyPort=$_port -Dhttp.proxyPort=$_port"
            ;;
        esac
        if [ -n "$_user" ]; then
          JDK_JAVA_OPTIONS="$JDK_JAVA_OPTIONS -Dhttps.proxyUser=$_user -Dhttp.proxyUser=$_user"
          case "$_auth" in
            *:*) JDK_JAVA_OPTIONS="$JDK_JAVA_OPTIONS -Dhttps.proxyPassword=$_pass -Dhttp.proxyPassword=$_pass" ;;
          esac
        fi
      fi
    fi
  fi
  if [ -n "${GRADLE_USER_HOME:-}" ] && command -v flock >/dev/null 2>&1; then
    cmd=(flock -w 1800 "$GRADLE_USER_HOME/build.lock" "${cmd[@]}")
    if [ -d "$HOME/.build-semaphore" ]; then
      local slot
      slot="$(_shared_files_build_slot)"
      cmd=(flock -w 1800 "$slot" "${cmd[@]}")
    fi
  fi
  "${cmd[@]}"
}

if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  set -euo pipefail
  case "${1:-}" in
    sync) shared_files_sync ;;
    lock) shared_files_lock_write ;;
    *) log "usage: $0 sync|lock" >&2; exit 2 ;;
  esac
fi
