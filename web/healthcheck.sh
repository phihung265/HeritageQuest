#!/bin/sh
set -eu
# One local check via Nginx, then six internal checks including the SQL pools.
wget -q -T 3 -O /dev/null http://127.0.0.1/healthz
for service in $HQ_WAIT_FOR_API; do
    wget -q -T 3 -O /dev/null "http://$service/actuator/health" || {
        echo "Not ready: $service" >&2
        exit 1
    }
done
