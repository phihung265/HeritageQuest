set -eu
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
