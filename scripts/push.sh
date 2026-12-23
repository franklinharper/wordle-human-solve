#!/usr/bin/env bash
# push.sh — thin delegate to the shared-files item of the same
# name (the push-script item; see the shared-files repo's
# README). The real script lives in the clone at
# ../shared-files/scripts/; this file sets the project root
# for it and hands over.
#
# Two bootstrap steps are this file's own, because the clone's
# script cannot do them for itself:
#   - creating the clone when it is missing;
#   - getting the clone to a state that HAS the item script: a
#     clone checked out at a release older than the push-script
#     item either lacks scripts/push.sh entirely (v1, v2) or
#     carries the pre-item standalone form, which derives its
#     project root from its own location — the clone — instead
#     of SHARED_FILES_PROJECT_DIR (v3). The bootstrap test is
#     therefore the contract marker in the script, not the
#     file's presence. Under SHARED_FILES_PIN (the publish
#     gate) the pinned commit is checked out here, fatally on
#     failure; otherwise, when the marker is absent, the newest
#     release tag is.
set -euo pipefail
PROJECT_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
_sf_clone="$PROJECT_ROOT/shared-files"
if [ ! -d "$_sf_clone/.git" ]; then
  git clone --quiet git@github.com:franklinharper/shared-files.git "$_sf_clone" || {
    echo "push: cannot clone the shared-files repo — clone it manually:
  git clone git@github.com:franklinharper/shared-files.git shared-files" >&2
    exit 1
  }
fi
if [ -n "${SHARED_FILES_PIN:-}" ]; then
  git -C "$_sf_clone" fetch --quiet --tags origin \
    && git -C "$_sf_clone" checkout --quiet "$SHARED_FILES_PIN" || {
      echo "push: cannot check out pinned commit $SHARED_FILES_PIN in the shared-files clone" >&2
      exit 1
    }
elif ! grep -q 'SHARED_FILES_PROJECT_DIR' "$_sf_clone/scripts/push.sh" 2>/dev/null; then
  git -C "$_sf_clone" fetch --quiet --tags origin \
    && _sf_tag="$(git -C "$_sf_clone" tag --list 'v[0-9]*' --sort=-version:refname | head -n 1)" \
    && [ -n "$_sf_tag" ] \
    && git -C "$_sf_clone" checkout --quiet "$_sf_tag" \
    && grep -q 'SHARED_FILES_PROJECT_DIR' "$_sf_clone/scripts/push.sh" || {
      echo "push: the shared-files clone holds no release with the push script — cannot bootstrap" >&2
      exit 1
    }
fi
export SHARED_FILES_PROJECT_DIR="$PROJECT_ROOT"
exec "$_sf_clone/scripts/push.sh" "$@"
