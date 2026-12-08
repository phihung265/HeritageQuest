param([string]$BaseUrl='http://localhost:8080')
$ErrorActionPreference='Stop'
function Get-SyncState([Guid]$id) {
    $query="SET NOCOUNT ON; SELECT syncState FROM HQ_CheckIn.dbo.CheckIns WHERE checkInId='$id';"
    $lines=$query | docker compose exec -T sqlserver bash -c 'SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -U sa -C -b -W -h -1'
    if ($LASTEXITCODE) { throw 'SQL query failed' }
    return ($lines -join '').Trim()
}
docker compose stop progress-fixture
if ($LASTEXITCODE) { throw 'Could not stop the fixture' }
try {
    $id=& "$PSScriptRoot/test-gateway.ps1" -BaseUrl $BaseUrl
    Start-Sleep -Seconds 4
    if ((Get-SyncState $id) -ne 'PENDING') { throw 'Expected durable PENDING check-in' }
} finally { docker compose start progress-fixture | Out-Host }
for ($i=0; $i -lt 30; $i++) {
    if ((Get-SyncState $id) -eq 'SYNCED') { break }
    Start-Sleep -Seconds 2
}
if ((Get-SyncState $id) -ne 'SYNCED') { throw 'Progress delivery timed out' }
'import sqlite3,sys; assert sqlite3.connect("/state/receipts.db").execute("select count(*) from receipts where id=?", (sys.argv[1],)).fetchone()[0]==1' | docker compose exec -T progress-fixture python - $id
if ($LASTEXITCODE) { throw 'Expected one Progress receipt' }
Write-Host "PASS persisted while Progress was offline, then SYNCED with one receipt for $id."
