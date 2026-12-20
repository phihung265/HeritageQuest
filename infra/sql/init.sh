set -eu
case "${HQ_SEED_MODE:-demo}" in demo|none) ;; *) echo "Invalid HQ_SEED_MODE" >&2; exit 1 ;; esac
# Limit sqlcmd substitution to a safe literal alphabet.
[[ "$CheckinPassword" =~ ^[A-Za-z0-9_]{16,100}$ ]] || { echo 'Invalid CHECKIN_DB_PASSWORD format' >&2; exit 1; }
/opt/mssql-tools18/bin/sqlcmd -S sqlserver -U sa -C -b -i /sql/init.sql
[[ "$PoiPassword" =~ ^[A-Za-z0-9_]{16,100}$ && "$TourPassword" =~ ^[A-Za-z0-9_]{16,100}$ ]] || { echo 'Invalid catalog password format' >&2; exit 1; }
[[ "$AuthPassword" =~ ^[A-Za-z0-9_]{16,100}$ ]] || { echo 'Invalid AUTH_DB_PASSWORD format' >&2; exit 1; }
for script in auth poi tour checkin; do
    /opt/mssql-tools18/bin/sqlcmd -S sqlserver -U sa -C -b -i "/sql/$script.sql"
done
[[ "$RewardPassword" =~ ^[A-Za-z0-9_]{16,100}$ ]] || { echo 'Invalid REWARD_DB_PASSWORD format' >&2; exit 1; }
/opt/mssql-tools18/bin/sqlcmd -S sqlserver -U sa -C -b -i /sql/reward.sql

for script in /sql/migrations/V*.sql; do
    /opt/mssql-tools18/bin/sqlcmd -S sqlserver -U sa -C -b -i "$script"
done
if [[ "${HQ_SEED_MODE:-demo}" == demo ]]; then
    for script in demo-poi demo-tour; do
        /opt/mssql-tools18/bin/sqlcmd -S sqlserver -U sa -C -b -i "/sql/$script.sql"
    done
fi
