#!/bin/sh
set -eu

# Docker Desktop can restart containers without Compose's dependency ordering.
# Leave the stand-alone web/fixture setup unchanged.
[ -n "${HQ_WAIT_FOR_API:-}" ] || exit 0
deadline=$(( $(date +%s) + 90 ))
while :; do
    pending=
    for endpoint in $HQ_WAIT_FOR_API; do
        if ! nc -z -w 1 "${endpoint%:*}" "${endpoint#*:}" 2>/dev/null; then
            pending=$endpoint
            break
        fi
    done
    [ -n "$pending" ] || exit 0
    if [ "$(date +%s)" -ge "$deadline" ]; then
        echo "Still waiting for $pending after 90s. Starting web with reduced availability." >&2
        exit 0
    fi
    sleep 1
done
