#!/usr/bin/env bash
# push.sh — the gated push (the scripts carry the gate;
# design of record, 2026-12-20).
#
#   scripts/push.sh [branch] [extra git-push args...]
#
# Pushes HEAD to origin <branch> (default: the current branch),
# but only after two checks pass on this exact history and tree:
#
#   - The protected check (design of record, 2026-12-22). Every
#     shared.lock in the repo may declare a protected: line —
#     a comma-separated list of paths, relative to the lock's
#     own directory: an entry ending in "/" protects a whole
#     directory, any other entry protects one exact file, and
#     "none" declares an explicitly empty set. The protected
#     set for a push is the union of the declarations at the
#     remote tip and at HEAD, across every lock in the repo,
#     so shrinking a declaration cannot unprotect a path in
#     the same push. Every commit in the push range that
#     touches a protected path — or that changes any lock's
#     gate: or protected: value — must carry a marker line in
#     its own message:
#       PROTECTED TEST CHANGE: <reason> [approved by <name>, YYYY-MM-DD]
#     with a real approval date not after the commit's date.
#     The marker declares the owner's explicit one-off
#     approval for that change; it never substitutes for it.
#     The check runs first — before the bypass and before any
#     stamp reuse — and the branch is fetched first: a failed
#     fetch, or a non-fast-forward push, is refused outright.
#   - The gate: the repo's declared gate (shared.lock's gate:
#     line) has passed on this exact tree:
#
#   - A declared bypass skips the gate (never the protected
#     check): a line "UNVERIFIED PUSH: <reason>" in the head
#     commit's message. The nightly review surfaces declared
#     bypasses; an undeclared one is a breach.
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
#     way past the gate.
#
# Branch deletions and tag pushes land no code and stay plain
# git push; this script covers the code-landing shape.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$(pwd)
LOCK="$ROOT/shared.lock"
GIT_DIR=$(git rev-parse --git-dir)
REPO_ROOT=$(git rev-parse --show-toplevel)
EMPTY_TREE=4b825dc642cb6eb9a060e54bf8d69288fbee4904

refuse() { echo "push: $*" >&2; exit 1; }

BRANCH=${1:-$(git branch --show-current)}
[ -n "$BRANCH" ] || refuse "not on a branch — nothing to push"
if [ $# -gt 0 ]; then shift; fi

# --- Protected check: fetch, range, non-fast-forward --------------------
# Fetch the branch first and fail closed: without a fresh
# remote tip there is no trustworthy range to check.
if ! git fetch --quiet origin "+refs/heads/$BRANCH:refs/remotes/origin/$BRANCH"; then
  # A fetch can only legitimately fail here when the branch
  # does not exist on the remote yet (a first push). Any
  # other failure — network, credentials, a remote tip we
  # cannot list — refuses the push.
  if ! remote_listing=$(git ls-remote origin "refs/heads/$BRANCH" 2>/dev/null); then
    refuse "cannot fetch origin/$BRANCH — push refused (fail closed)"
  fi
  [ -z "$remote_listing" ] \
    || refuse "cannot fetch origin/$BRANCH — push refused (fail closed)"
  echo "push: origin/$BRANCH does not exist yet — first push"
fi

REMOTE_TIP=""
if git rev-parse --verify --quiet "refs/remotes/origin/$BRANCH" >/dev/null; then
  REMOTE_TIP=$(git rev-parse "refs/remotes/origin/$BRANCH")
fi

if [ -n "$REMOTE_TIP" ]; then
  # Non-fast-forward pushes are refused outright — no marker
  # and no bypass stands in for rewriting shared history.
  git merge-base --is-ancestor "$REMOTE_TIP" HEAD \
    || refuse "origin/$BRANCH is not an ancestor of HEAD — non-fast-forward push refused; pull --rebase first"
  RANGE_COMMITS=$(git -C "$REPO_ROOT" rev-list "$REMOTE_TIP..HEAD")
  BASE_REV=$REMOTE_TIP
else
  RANGE_COMMITS=$(git -C "$REPO_ROOT" rev-list HEAD --not --remotes)
  BASE_REV=""
fi

# --- Protected check: the declared set -----------------------------------
# Lock content at a revision (empty when the lock — or the
# revision, for a first push's base — does not exist).
lock_content_at() {
  if [ -n "$1" ] && git -C "$REPO_ROOT" cat-file -e "$1:$2" 2>/dev/null; then
    git -C "$REPO_ROOT" show "$1:$2"
  fi
}

# The parsed value of a lock line ("gate:" / "protected:"):
# the text after the first colon, trimmed. Empty when absent.
lock_value() {
  printf '%s\n' "$2" | grep -E "^$1:" | head -n 1 | cut -d: -f2- \
    | sed 's/^ *//; s/ *$//' || true
}

# The protected entries a lock content declares, one per
# line, translated to repo-root paths (entries are relative
# to the lock's own directory). "none" declares no entries.
lock_entries() {
  local lock_path=$1 content=$2 value entry dir
  value=$(lock_value "protected" "$content")
  [ -n "$value" ] || return 0
  [ "$value" = "none" ] && return 0
  dir=$(dirname "$lock_path")
  [ "$dir" = "." ] && dir=""
  printf '%s' "$value" | tr ',' '\n' | sed 's/^ *//; s/ *$//' | grep -v '^$' \
    | while IFS= read -r entry; do
        if [ -n "$dir" ]; then echo "$dir/$entry"; else echo "$entry"; fi
      done || true
}

lock_paths_at() {
  if [ -n "$1" ]; then
    git -C "$REPO_ROOT" ls-tree -r --name-only "$1" \
      | grep -E '(^|/)shared\.lock$' || true
  fi
}

LOCK_PATHS=$( { lock_paths_at "$BASE_REV"; lock_paths_at HEAD; } | sort -u )

PROTECTED_ENTRIES=""
while IFS= read -r lock_path; do
  [ -n "$lock_path" ] || continue
  PROTECTED_ENTRIES="$PROTECTED_ENTRIES
$(lock_entries "$lock_path" "$(lock_content_at "$BASE_REV" "$lock_path")")
$(lock_entries "$lock_path" "$(lock_content_at HEAD "$lock_path")")"
done <<EOF
$LOCK_PATHS
EOF
PROTECTED_ENTRIES=$(printf '%s\n' "$PROTECTED_ENTRIES" | grep -v '^$' | sort -u || true)

# Does a repo-root path fall under a protected entry?
path_protected() {
  local path=$1 entry
  while IFS= read -r entry; do
    [ -n "$entry" ] || continue
    case "$entry" in
      */) case "$path" in "$entry"*) return 0 ;; esac ;;
      *) [ "$path" = "$entry" ] && return 0 ;;
    esac
  done <<EOF
$PROTECTED_ENTRIES
EOF
  return 1
}

# A commit carries a valid marker when one of its message
# lines matches the anchored form and the approval date is
# a real calendar date not after the commit's own date.
marker_valid() {
  local commit=$1 message commit_date line date_part
  message=$(git -C "$REPO_ROOT" log -1 --format=%B "$commit")
  commit_date=$(git -C "$REPO_ROOT" log -1 --format=%cs "$commit")
  while IFS= read -r line; do
    date_part=$(printf '%s' "$line" | sed -nE \
      's/^PROTECTED TEST CHANGE: .+ \[approved by .+, ([0-9]{4}-[0-9]{2}-[0-9]{2})\] *$/\1/p')
    [ -n "$date_part" ] || continue
    if [ "$(date -d "$date_part" +%F 2>/dev/null || echo invalid)" = "$date_part" ] \
       && [[ ! "$date_part" > "$commit_date" ]]; then
      return 0
    fi
  done <<EOF
$message
EOF
  return 1
}

# --- Protected check: every commit in the range ---------------------------
while IFS= read -r commit; do
  [ -n "$commit" ] || continue
  parent=$(git -C "$REPO_ROOT" rev-parse --verify --quiet "$commit^1" 2>/dev/null || echo "")
  parent_rev=${parent:-$EMPTY_TREE}
  changed=$(git -C "$REPO_ROOT" diff --name-status -M "$parent_rev" "$commit" \
    | awk -F'\t' '{print $2; if (NF > 2) print $3}')
  touched=""
  while IFS= read -r path; do
    [ -n "$path" ] || continue
    if path_protected "$path"; then
      touched="$touched $path"
    fi
  done <<EOF
$changed
EOF
  # Self-protection: a change to any lock's gate: or
  # protected: value is itself a protected change.
  while IFS= read -r lock_path; do
    [ -n "$lock_path" ] || continue
    parent_content=$(lock_content_at "$parent" "$lock_path")
    commit_content=$(lock_content_at "$commit" "$lock_path")
    if [ "$(lock_value "gate" "$parent_content")" != "$(lock_value "gate" "$commit_content")" ] \
       || [ "$(lock_value "protected" "$parent_content")" != "$(lock_value "protected" "$commit_content")" ]; then
      touched="$touched $lock_path(declaration)"
    fi
  done <<EOF
$LOCK_PATHS
EOF
  [ -z "$touched" ] && continue
  marker_valid "$commit" \
    || refuse "commit $commit touches protected path(s)$touched without a valid marker line — push refused (fail closed). A protected change needs, in that commit's own message: PROTECTED TEST CHANGE: <reason> [approved by <name>, YYYY-MM-DD]"
  echo "push: commit $commit carries a valid PROTECTED TEST CHANGE marker for:$touched"
done <<EOF
$RANGE_COMMITS
EOF

# --- Declared bypass -----------------------------------------------------
head_message=$(git log -1 --format=%B HEAD)
if printf '%s\n' "$head_message" | grep -qE '^UNVERIFIED PUSH: .+'; then
  echo "push: declared bypass in the head commit — gate skipped:"
  printf '%s\n' "$head_message" | grep -E '^UNVERIFIED PUSH: .+' | head -n 1
  git push origin "$BRANCH" "$@"
  exit 0
fi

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
