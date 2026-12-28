#!/usr/bin/env bash
# Entry point: self-updating Gradle build + run, so the tools are
# usable from the command line without invoking Gradle directly.
#
# Steady state (no source changes): git pull, skip the build entirely
# via the mtime guard, run the installed app. On source changes:
# rebuild through the full check gate, then run. A failing build
# stops the run —
# there is no fallback to the previous install (Frank's
# no-fallbacks rule, 2026-12-02: a stale binary reporting as the
# new code is worse than no run at all).
#
# Usage: ./run.sh patterns "pt___" | ./run.sh analysis |
#        ./run.sh fetch | ./run.sh deck |
#        ./run.sh board <screenshot> RAISE,... [--prefixes]
#        ./run.sh simulate SAUCE | ./run.sh simulate --all |
#        ./run.sh simulate --replay |
#        ./run.sh shape <word>...
#        ./run.sh rank [WORD:PATTERN ...] [--top N] [--played WORD]
#        ./run.sh fit
#
# After every run, however it ends, the script names any untracked
# files in the working tree (the stray check, Frank, 2026-12-13):
# a generated snapshot (strategy.html, 2026-12-07) sat untracked in
# this tree for six days, invisible, and was then swept into a
# commit by git add -A. A warning, not a failure — new source files
# are legitimately untracked until staged — but a stray's lifetime
# is now one run instead of a week, and it surfaces at the delivery
# moment, while the commit is being assembled.
set -uo pipefail
cd "$(dirname "$0")"

APP_ID="wordle"   # must match build/install/<name>
APP_BIN="build/install/$APP_ID/bin/$APP_ID"

# --- logging -------------------------------------------------------------
# The house logging entry point for shell: every diagnostic line
# carries its own UTC timestamp in the declared format — ISO-8601,
# second precision, Z suffix — a space, then the message. log() is
# stream-neutral: the call site chooses the stream (>&2 for
# errors, stdout for progress records). Every line of a multi-line
# message is stamped, all from the one instant captured at entry.
log() {
    local ts line
    ts="$(date -u +%FT%TZ)"
    while IFS= read -r line; do
        printf '%s %s\n' "$ts" "$line"
    done <<< "$*"
}

# The stray check, installed as an EXIT trap so it runs on every
# exit path — a normal run, the app's own failure, and each early
# exit 1 below (proxy parse, git pull, build): the build-failure
# path is precisely a delivery moment where a stray must not slip
# past unnamed (review F1, 2026-12-14; the check originally sat
# after the app call only, so the header's "however it ends"
# overstated its coverage). A warning only — the trap never calls
# exit, so the run's own exit status is preserved.
report_strays() {
    local untracked
    untracked="$(git status --porcelain --untracked-files=all 2>/dev/null |
        sed -n 's/^?? //p')"
    if [ -n "$untracked" ]; then
        log "run.sh: WARNING — untracked files in the working tree:" >&2
        log "$(printf '%s\n' "$untracked" | sed 's/^/  /')" >&2
        log "run.sh: a repo tree holds tracked content and ignored build output only — move generated or scratch files out, or stage the ones that belong." >&2
    fi
}
trap report_strays EXIT

# Per-project Gradle home (Frank, 2026-12-22; see TOOLS.md "Gradle
# homes"): in the sandbox, builds run in this project's own Gradle
# home, so this repo never contends on another project's
# file-access journal, and its builds reuse its own daemon. The
# JVM cluster home (2026-11-17) is the selection when the
# per-project home has not been seeded. Elsewhere (neither home
# present) the default applies.
if [ -d "$HOME/.gradle-wordle-human-solve" ] || [ -d "$HOME/.gradle-jvm" ]; then
    if [ -d "$HOME/.gradle-wordle-human-solve" ]; then
        export GRADLE_USER_HOME="$HOME/.gradle-wordle-human-solve"
    else
        export GRADLE_USER_HOME="$HOME/.gradle-jvm"
    fi
    # Pin the build environment inside the sandbox (same
    # derivation as android-build.sh): a Gradle daemon's identity
    # is its JVM + jvmargs, so a caller shell missing JAVA_HOME /
    # JDK_JAVA_OPTIONS forks a second, differently-spec'd daemon
    # on a new random port — a fresh approval card — and on this
    # sandbox (localhost resolves to ::1, daemons bind 127.0.0.1)
    # its handshake fails outright. Deriving the env here makes
    # every invocation present the identical spec, so the project's
    # daemon starts once and is reused. The proxy credentials
    # rotate per boot: read them fresh from $https_proxy, never
    # persisted.
    if [ -d "$HOME/jdk-21" ]; then
        export JAVA_HOME="$HOME/jdk-21"
        export PATH="$JAVA_HOME/bin:$PATH"
    fi
    export JDK_JAVA_OPTIONS="-Djava.net.preferIPv4Stack=true"
    if [ -n "${https_proxy:-}" ]; then
        # Pure-shell proxy parse (the same splits as the
        # ops.sh scripts): no interpreter in the build path,
        # and no eval of text generated from the
        # credential-bearing URL. The sandbox credential is
        # alphanumeric, so the first-@ / first-: splits are
        # exact for the URL this sandbox issues. A part the
        # URL does not carry stays absent: a split on a
        # missing delimiter returns the whole string, so
        # the port flag is emitted only when the host part
        # contains ':' and the password flag only when the
        # auth part does (review F1, 2026-11-20). Residual
        # forms fail loudly instead of being misparsed: a
        # path suffix is stripped, a present port must be
        # numeric, and a password with an empty user is an
        # error (review F1, 2026-11-21).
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
            log "run.sh: proxy URL has a password but no user" >&2
            exit 1
        fi
        _host="${_hostport%%:*}"
        JDK_JAVA_OPTIONS="$JDK_JAVA_OPTIONS -Dhttps.proxyHost=$_host -Dhttp.proxyHost=$_host"
        case "$_hostport" in
            *:*)
                _port="${_hostport##*:}"
                case "$_port" in
                    ''|*[!0-9]*)
                        log "run.sh: proxy port '$_port' is not numeric" >&2
                        exit 1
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
        unset _rest _auth _hostport _user _pass _host _port
    fi
fi

# A failed self-update fails the run: running stale code as if the
# update had succeeded would hide a broken repo or network. (No
# fallbacks unless explicitly authorized — Frank, 2026-12-02.)
if ! git pull --ff-only -q 2>/dev/null; then
    log "git pull failed" >&2
    exit 1
fi

# Sync the shared-files clone the build consumes (the detekt
# config and the house rules) to the newest release. A moved
# release is a build input the mtime guard below cannot see, so
# it forces a rebuild. A failed sync fails the run, like the pull
# above; the one exception is the shared-files offline rule
# (fetch failed → build against the clone as it stands, logged
# loudly by the sync itself).
sf_before="$(git -C shared-files rev-parse HEAD 2>/dev/null || echo none)"
source scripts/shared-files.sh
if ! shared_files_sync; then
    log "shared-files sync failed" >&2
    exit 1
fi
sf_after="$(git -C shared-files rev-parse HEAD 2>/dev/null || echo none)"

# Rebuild only when build inputs are newer than the installed app.
needs_build=false
if [ ! -x "$APP_BIN" ]; then
    needs_build=true
else
    while IFS= read -r f; do
        if [ "$f" -nt "$APP_BIN" ]; then needs_build=true; break; fi
    done < <(find src build.gradle.kts settings.gradle.kts gradle.properties gradle/libs.versions.toml -type f 2>/dev/null)
    if [ "$sf_before" != "$sf_after" ]; then needs_build=true; fi
fi
if "$needs_build"; then
    log "sources changed, rebuilding"
    # Builds run on this project's own daemon (no --no-daemon),
    # serialized per Gradle home by flock: a concurrent build in this
    # home queues here instead of timing out on the journal lock.
    # The full check gates the install: installDist never runs if
    # tests, detekt or spotless fail — the uniform gate, timers
    # included (Frank, 2026-12-13: a gate that skips the checks
    # swallows their errors; a test-only gate let red detekt +
    # spotless ship on new files in fda31e7).
    GRADLE_CMD=(./gradlew check installDist)
    if command -v flock >/dev/null 2>&1 &&
        [ -n "${GRADLE_USER_HOME:-}" ]; then
        GRADLE_CMD=(flock -w 1800 "$GRADLE_USER_HOME/build.lock"
            ./gradlew check installDist)
    fi
    if ! "${GRADLE_CMD[@]}"; then
        log "build failed — not running the previous install" >&2
        exit 1
    fi
fi

# The app is the last command: the script leaves with its exit
# status, and the EXIT trap above runs the stray check on the
# way out.
"$APP_BIN" "$@"
