#!/usr/bin/env bash
# Reuse downloaded dependencies after a transport timeout. Never accept a failed build.
set -euo pipefail
log=$(mktemp)
trap 'rm -f "$log"' EXIT
for attempt in 1 2 3; do
    if "$@" 2>&1 | tee "$log"; then
        exit 0
    else
        status=$?
    fi
    if [[ $attempt == 3 ]] || ! grep -Eiq 'timed out|HttpTimeoutException|Connection reset|HTTP (error |status code )?(429|50[234])' "$log"; then
        exit "$status"
    fi
    echo "Download interrupted. Retrying with the same Gradle cache."
    sleep "$((attempt * 5))"
done
