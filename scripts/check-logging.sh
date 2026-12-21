#!/usr/bin/env bash
# check-logging.sh — the shell half of the logging standard
# (AGENTS.md "Logging"), run by scripts/gate.sh.
#
# In the service scripts named below, every diagnostic echo/printf
# goes through log() — a bare echo/printf prints a line with no
# timestamp, which is the defect the standard exists to prevent.
# Lines that are not diagnostics — file content (heredoc bodies,
# the heartbeat JSON), parseable output, stdout progress notices —
# carry a `# log-allow: <reason>` marker on the line above; the
# marker covers the lines below it up to the next blank line.
# Value-producing echo/printf inside $(...) (an `|| echo none`
# fallback value, a printf building a string) are not output and
# are not flagged. The log() definition itself is exempt.
#
# The list is explicit by design: a new service script joins it by
# being named here, and developer tooling (scripts/build.sh,
# gate.sh, push.sh) is attended and out of scope.
set -euo pipefail
cd "$(dirname "$0")/.."

SERVICE_SCRIPTS=(run.sh scripts/shared-files.sh)

status=0
for f in "${SERVICE_SCRIPTS[@]}"; do
  violations="$(awk '
    function flag() {
      printf "%s:%d: %s\n", FILENAME, FNR, $0
    }
    BEGIN { heredoc = ""; inlog = 0; allow = 0 }
    {
      line = $0
      if (heredoc != "") {
        if (line == heredoc) heredoc = ""
        next
      }
      if (line ~ /^[[:space:]]*$/) { allow = 0; next }
      if (line ~ /log-allow:/) { allow = 1; next }
      if (line ~ /^[[:space:]]*#/) next
      if (inlog) {
        if (line ~ /^[[:space:]]*}[[:space:]]*$/) inlog = 0
        next
      }
      if (line ~ /^[[:space:]]*log\(\)[[:space:]]*\{/) { inlog = 1; next }
      if (match(line, /<<-?[[:space:]]*['\''"]?[A-Za-z_][A-Za-z0-9_]*/)) {
        hd = substr(line, RSTART, RLENGTH)
        gsub(/<<-?[[:space:]]*['\''"]?/, "", hd)
        heredoc = hd
      }
      if (allow) next
      # echo/printf at a statement position: line start, or after
      # ; { | || or && — but not inside a $(...) value on the line.
      if (match(line, /(^|[;{|]|\|\||&&)[[:space:]]*(echo|printf)([[:space:]]|$)/)) {
        dollar = index(line, "$(")
        if (dollar == 0 || dollar > RSTART) flag()
      }
    }
  ' "$f")"
  if [ -n "$violations" ]; then
    echo "check-logging: bare echo/printf in $f — route diagnostics through log(), or mark payload with # log-allow:" >&2
    echo "$violations" >&2
    status=1
  fi
done
exit "$status"
