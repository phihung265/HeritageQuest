param([string]$BaseUrl='http://localhost:8080', [switch]$LostReply)
$ErrorActionPreference='Stop'

function Get-Delivery([Guid]$id) {
    $query="SET NOCOUNT ON; SELECT CONCAT(syncState,',',tries) FROM HQ_CheckIn.dbo.CheckIns WHERE checkInId='$id';"
    $lines=$query | docker compose exec -T sqlserver bash -c 'SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -U sa -C -b -W -h -1'
    if ($LASTEXITCODE) { throw 'SQL query failed' }
    $fields=(($lines -join '').Trim()).Split(',')
    if ($fields.Count -ne 2) { throw "Missing delivery row for $id" }
    return [PSCustomObject]@{State=$fields[0]; Tries=[int]$fields[1]}
}

function Wait-Delivery([Guid]$id, [string]$state, [int]$minimumTries) {
    $deadline=[DateTimeOffset]::UtcNow.AddSeconds(60)
    do {
        $row=Get-Delivery $id
        if ($row.State -eq $state -and $row.Tries -ge $minimumTries) { return $row }
        if ($row.State -eq 'REVIEW') { throw "Delivery needs review after $($row.Tries) attempts: $id" }
        Start-Sleep -Seconds 1
    } while ([DateTimeOffset]::UtcNow -lt $deadline)
    throw "Expected $state for $id, last state $($row.State) after $($row.Tries) attempts"
}

$progressUrl=docker compose exec -T checkin printenv PROGRESS_URL
if ($LASTEXITCODE -or $progressUrl.TrimEnd('/') -ne 'http://progress-fixture:8080') {
    throw 'Run this test with the local demo Progress fixture.'
}
if ($LostReply) {
    $user='lost-ack-'+[Guid]::NewGuid().ToString('N')
    $marker="/tmp/$user"
    docker compose exec -T progress-fixture touch $marker
    if ($LASTEXITCODE) { throw 'Could not arm the one-shot fixture fault' }
    try {
        $id=& "$PSScriptRoot/test-gateway.ps1" -BaseUrl $BaseUrl -UserId $user
        $delivery=Wait-Delivery $id 'SYNCED' 2
        docker compose exec -T progress-fixture test ! -e $marker
        if ($LASTEXITCODE) { throw 'Fixture did not drop the first reply' }
    } finally {
        docker compose exec -T progress-fixture rm -f $marker
    }
} else {
    docker compose stop progress-fixture
    if ($LASTEXITCODE) { throw 'Could not stop the fixture' }
    try {
        $id=& "$PSScriptRoot/test-gateway.ps1" -BaseUrl $BaseUrl
        # ProgressDelivery increments tries when it claims a row, before the HTTP call.
        # Keep the fixture offline until a second claim proves the first was retried.
        $null=Wait-Delivery $id 'PENDING' 2
    } finally {
        docker compose start progress-fixture | Out-Host
        if ($LASTEXITCODE) { throw 'Could not restart the Progress fixture' }
    }
    $delivery=Wait-Delivery $id 'SYNCED' 2
}

'import sqlite3,sys; assert sqlite3.connect("/state/receipts.db").execute("select count(*) from receipts where id=?", (sys.argv[1],)).fetchone()[0]==1' | docker compose exec -T progress-fixture python - $id
if ($LASTEXITCODE) { throw 'Expected exactly one Progress receipt' }
Write-Host "PASS $id reached SYNCED after $($delivery.Tries) attempts with one receipt."
