$ErrorActionPreference = 'Stop'
$progressUrl = docker compose exec -T checkin printenv PROGRESS_URL
if ($LASTEXITCODE -or $progressUrl.TrimEnd('/') -ne 'http://progress-fixture:8080') {
    throw 'This regression test requires the local demo Progress fixture.'
}

function Invoke-TestSql([string]$query) {
    $lines = "SET NOCOUNT ON; $query" | docker compose exec -T sqlserver bash -c 'SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -U sa -d HQ_CheckIn -C -b -W -h -1'
    if ($LASTEXITCODE) { throw 'SQL query failed' }
    return ($lines -join '').Trim()
}

# Simulate database rows left behind by a worker crash, without interrupting live requests.
$lastChance = [guid]::NewGuid().ToString()
$exhausted = [guid]::NewGuid().ToString()
$legacy = [guid]::NewGuid().ToString()
$ids = "'$lastChance','$exhausted','$legacy'"
$user = 'lease-test-' + [guid]::NewGuid().ToString('N')
$null = Invoke-TestSql @"
INSERT dbo.CheckIns(checkInId,userId,tourId,questId,poiId,verifiedAt,earnedPoints,tries,nextTry)
VALUES ('$lastChance','$user','tour-101','lease-five','poi-001',SYSUTCDATETIME(),50,5,SYSUTCDATETIME()),
       ('$exhausted','$user','tour-101','lease-six','poi-001',SYSUTCDATETIME(),50,6,SYSUTCDATETIME()),
       ('$legacy','$user','tour-101','lease-seven','poi-001',SYSUTCDATETIME(),50,7,SYSUTCDATETIME());
"@

$deadline = [DateTimeOffset]::UtcNow.AddSeconds(60)
do {
    $matches = Invoke-TestSql @"
SELECT COUNT(*) FROM dbo.CheckIns WHERE userId='$user' AND (
    (checkInId='$lastChance' AND tries=6 AND syncState='SYNCED') OR
    (checkInId='$exhausted' AND tries=6 AND syncState='REVIEW') OR
    (checkInId='$legacy' AND tries=7 AND syncState='REVIEW'));
"@
    if ($matches -eq '3') { break }
    Start-Sleep -Seconds 1
} while ([DateTimeOffset]::UtcNow -lt $deadline)
if ($matches -ne '3') { throw "Unexpected worker states. Inspect dbo.CheckIns for user $user." }

@'
import sqlite3, sys
ids = sys.argv[1:]
with sqlite3.connect("/state/receipts.db") as db:
    rows = db.execute("SELECT id FROM receipts WHERE id IN (?,?,?)", ids).fetchall()
    if rows != [(ids[0],)]:
        sys.exit(f"Unexpected receipts: {rows}")
    db.execute("DELETE FROM receipts WHERE id=?", (ids[0],))
'@ | docker compose exec -T progress-fixture python - $lastChance $exhausted $legacy
if ($LASTEXITCODE) { throw "Progress receipt verification failed for $user" }
$null = Invoke-TestSql "DELETE FROM dbo.CheckIns WHERE userId='$user' AND checkInId IN ($ids);"
Write-Host 'PASS expired lease: attempt 6 delivered once; rows already at 6 or 7 went to REVIEW without another delivery.'
