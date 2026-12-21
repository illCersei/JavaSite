#!/usr/bin/env bash
set -euo pipefail

# Retry temporary repository rate limits without hiding build or test failures.
if (( $# == 0 )); then
  echo 'Usage: maven-ci.sh <Maven goals and options>' >&2
  exit 64
fi

maven_log=$(mktemp)
trap 'rm -f -- "$maven_log"' EXIT

for attempt in 1 2 3; do
  update_options=()
  if (( attempt > 1 )); then
    # Maven caches failed artifact downloads; force another repository request.
    update_options=(-U)
  fi

  set +e
  mvn -B --no-transfer-progress "${update_options[@]}" "$@" 2>&1 | tee "$maven_log"
  statuses=("${PIPESTATUS[@]}")
  set -e
  if (( statuses[1] != 0 )); then
    exit "${statuses[1]}"
  fi
  result=${statuses[0]}
  if (( result == 0 )); then
    exit 0
  fi
  if ! grep -Eiq 'Could not transfer artifact.*(status code: 429|Too Many Requests)' "$maven_log"; then
    exit "$result"
  fi
  if (( attempt == 3 )); then
    echo '::error::Maven repository still returns HTTP 429 after 3 attempts. Retry this workflow later.'
    exit "$result"
  fi
  delay=$(( attempt * 15 ))
  echo "::warning::Maven repository returned HTTP 429; retrying in ${delay}s (attempt $(( attempt + 1 ))/3)."
  sleep "$delay"
done
