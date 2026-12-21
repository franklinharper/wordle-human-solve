#!/usr/bin/env bash
# push.sh — the gated push (the scripts carry the gate;
# design of record, 2026-12-20).
#
#   scripts/push.sh [branch] [extra git-push args...]
#
# Pushes HEAD to origin <branch> (default: the current branch),
# but only after the repo's declared gate (shared.lock's gate:
# line) has passed on this exact tree:
#
#   - A declared bypass skips the gate: a line
#     "UNVERIFIED PUSH: <reason>" in the head commit's message.
#     The nightly review surfaces declared bypasses; an
#     undeclared one is a breach.
#   - The working tree must be clean — checked before the gate
#     runs and again after. A gate that updates shared.lock's
#     resolved-* lines refuses this push: commit the update and
#     push again (the re-push re-runs the gate on the new HEAD).
#   - A green verdict is recorded in a stamp under .git/, keyed
#     to the HEAD commit and the shared-files clone's commit. A
#     later push of the same state reuses it and says so; any
#     change invalidates it.
#   - If the gate is not declared or cannot run, the push is
#     refused (fail closed). The declared bypass is the only
#     way past.
#
# Branch deletions and tag pushes land no code and stay plain
# git push; this script covers the code-landing shape.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
LOCK="$ROOT/shared.lock"
GIT_DIR=$(git rev-parse --git-dir)

refuse() { echo "push: $*" >&2; exit 1; }

BRANCH=${1:-$(git branch --show-current)}
[ -n "$BRANCH" ] || refuse "not on a branch — nothing to push"
if [ $# -gt 0 ]; then shift; fi

# --- Declared bypass -----------------------------------------------------
head_message=$(git log -1 --format=%B HEAD)
case "$head_message" in
  *"UNVERIFIED PUSH:"*)
    echo "push: declared bypass in the head commit — gate skipped:"
    printf '%s\n' "$head_message" | grep 'UNVERIFIED PUSH:' | head -n 1
    git push origin "$BRANCH" "$@"
    exit 0
    ;;
esac

# --- The gate declaration --------------------------------------------------
[ -f "$LOCK" ] \
  || refuse "no shared.lock in $ROOT — the gate is not declared; push refused (fail closed)"
GATE=$(grep -E '^gate:' "$LOCK" | head -n 1 | cut -d: -f2- | sed 's/^ *//')
[ -n "$GATE" ] \
  || refuse "shared.lock declares no gate: line — push refused (fail closed)"

# --- Dirty check, before -----------------------------------------------------
dirty=$(git status --porcelain)
[ -z "$dirty" ] || refuse "working tree is dirty — the gate certifies exactly what is pushed; commit or stash first:
$dirty"

# --- Pass stamp ------------------------------------------------------------------
clone_sha="-"
if [ -d "$ROOT/shared-files/.git" ]; then
  clone_sha=$(git -C "$ROOT/shared-files" rev-parse HEAD)
fi
head_sha=$(git rev-parse HEAD)
# The stamp is keyed to the gate command: two gated projects
# can share one .git (home-air's android and ops halves), and
# one project's pass must never stand in for another's gate.
STAMP="$GIT_DIR/gate-pass-stamp-$(printf '%s' "$GATE" | cksum | cut -d' ' -f1)"
if [ -f "$STAMP" ]; then
  stamp_head=$(sed -n '1p' "$STAMP")
  stamp_clone=$(sed -n '2p' "$STAMP")
  stamp_when=$(sed -n '3p' "$STAMP")
  if [ "$stamp_head" = "$head_sha" ] && [ "$stamp_clone" = "$clone_sha" ]; then
    echo "push: reusing the gate pass for $head_sha recorded $stamp_when (tree clean, shared-files clone unchanged)"
    git push origin "$BRANCH" "$@"
    exit 0
  fi
fi

# --- Run the gate --------------------------------------------------------------------
echo "push: running the gate: $GATE"
if ! sh -c "$GATE"; then
  refuse "gate failed — push refused"
fi

# --- Dirty check, after ------------------------------------------------------------------
dirty=$(git status --porcelain)
if [ -n "$dirty" ]; then
  case "$dirty" in
    *shared.lock*)
      refuse "the gate updated shared.lock — commit it and push again"
      ;;
    *)
      refuse "the gate left the working tree dirty — push refused:
$dirty"
      ;;
  esac
fi

# --- Record the pass and push ----------------------------------------------------------------
{
  echo "$head_sha"
  echo "$clone_sha"
  date '+%Y-%m-%d %H:%M:%S %Z'
} > "$STAMP"
echo "push: gate green for $head_sha"
git push origin "$BRANCH" "$@"
