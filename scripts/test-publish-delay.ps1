#Requires -Version 7.0
# Disposable local stack only. This deliberately holds SQL locks for 3–6 seconds.
param([Parameter(Mandatory)][ValidatePattern('^hq-[a-z0-9-]+-test$')][string]$Project)
$ErrorActionPreference='Stop'
$dc=@('compose','-p',$Project,'-f','compose.yaml','-f','compose.progress.yaml','-f','compose.deploy.yaml')
$address=docker @dc port web 80
if ($LASTEXITCODE -or $address -notmatch '^127\.0\.0\.1:\d+$') { throw 'Expected a local test web port' }
$url="http://$address/api/v1/tours/admin"
$headers=@{Authorization='Bearer '+(& "$PSScriptRoot/token.ps1" -Role ADMIN -UserId 'delay-test')}
$body=@{name='Thử đồng bộ chậm';quests=@(@{poiId='poi-001';expectedPoints=50},@{poiId='poi-002';expectedPoints=25})} |
    ConvertTo-Json -Depth 4
$sql='SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -U sa -d heritage_progress -C -b -W -h -1'
foreach ($table in 'HQ_POIContent.dbo.Pois','dbo.tour_quest_count') {
    $draft=(Invoke-RestMethod -Method Post -Uri $url -Headers $headers -ContentType application/json -Body $body).data
    $id=$draft.tourId
    if ($id -notmatch '^trip-[a-f0-9-]{36}$') { throw 'Missing draft' }
    $lock="BEGIN TRAN; SELECT COUNT(*) FROM $table WITH (TABLOCKX,HOLDLOCK); WAITFOR DELAY '00:00:06'; ROLLBACK;"
    docker @dc exec -T -d sqlserver bash -c ($sql+' -Q "'+$lock+'"')
    if ($LASTEXITCODE) { throw 'Could not start delay' }
    Start-Sleep -Milliseconds 400
    $timer=[Diagnostics.Stopwatch]::StartNew()
    $result=Invoke-RestMethod -Method Post -Uri "$url/$id/publish?revision=1" -Headers $headers -TimeoutSec 15
    $ms=$timer.ElapsedMilliseconds
    if ($ms -lt 4000 -or $result.data.state -ne 'PUBLISHED' -or $result.data.revision -ne 2) {
        throw "Expected one delayed publication for $id, elapsed ${ms}ms"
    }
    $check=@"
SET NOCOUNT ON;
IF NOT EXISTS (SELECT 1 FROM dbo.tour_quest_count WHERE tour_id='$id' AND total_quests=2 AND definition_revision=1)
    THROW 51000, 'Wrong definition', 1;
IF (SELECT COUNT(*) FROM dbo.content_unlock_rules WHERE tour_id='$id') <> 2
    OR (SELECT COUNT(DISTINCT quest_id) FROM dbo.content_unlock_rules WHERE tour_id='$id') <> 2
    THROW 51000, 'Missing or duplicate rules', 1;
"@
    $check | docker @dc exec -T sqlserver bash -c $sql
    if ($LASTEXITCODE) { throw 'Incorrect saved rules' }
    Write-Host "PASS $table, ${ms}ms, one publication, two distinct rules"
}

# The existing member must see the same progress even after a slow Progress read.
$member=@{Authorization='Bearer '+(& "$PSScriptRoot/token.ps1" -UserId 'usr-888')}
$detail="http://$address/api/v1/tours/tour-101"
$before=(Invoke-RestMethod $detail -Headers $member).data
if (!$before.joined -or !$before.completed.Count) { throw 'Expected a member with saved progress' }
$lock="BEGIN TRAN; SELECT COUNT(*) FROM dbo.user_tour_progress WITH (TABLOCKX,HOLDLOCK); WAITFOR DELAY '00:00:03'; ROLLBACK;"
docker @dc exec -T -d sqlserver bash -c ($sql+' -Q "'+$lock+'"')
if ($LASTEXITCODE) { throw 'Could not delay Progress read' }
Start-Sleep -Milliseconds 550
$timer=[Diagnostics.Stopwatch]::StartNew()
$after=(Invoke-RestMethod $detail -Headers $member -TimeoutSec 10).data
$ms=$timer.ElapsedMilliseconds
if ($ms -lt 1500 -or !$after.joined -or $before.progressPercent -ne $after.progressPercent -or
    (Compare-Object $before.completed $after.completed)) { throw "Lost or undelayed progress, ${ms}ms" }
Write-Host "PASS delayed tour detail, ${ms}ms, saved completions preserved"

# Verification must fit inside Check-in's 3s deadline without a second client POST.
$user='slow-visit-'+[guid]::NewGuid().ToString('N')
$visitor=@{Authorization='Bearer '+(& "$PSScriptRoot/token.ps1" -UserId $user)}
$null=Invoke-RestMethod "$detail/join" -Method Post -Headers $visitor
$visitor['Idempotency-Key']=[guid]::NewGuid().ToString()
$visit=@{tourId='tour-101';questId='quest-201';latitude=21.0285866;longitude=105.8358909;
    accuracy=4;capturedAt=[DateTimeOffset]::UtcNow.ToString('o')} | ConvertTo-Json
$request=@{Uri="http://$address/api/v1/checkin/verify";Method='POST';Headers=$visitor;Body=$visit;
    ContentType='application/json';TimeoutSec=10}
docker @dc exec -T -d sqlserver bash -c ($sql+' -Q "'+$lock+'"')
if ($LASTEXITCODE) { throw 'Could not delay check-in verification' }
Start-Sleep -Milliseconds 750
$timer.Restart()
$first=Invoke-WebRequest @request
$ms=$timer.ElapsedMilliseconds
if ($first.StatusCode -ne 201 -or $ms -lt 1500 -or !($first.Content|ConvertFrom-Json).data.checkInId) {
    throw "Expected one delayed check-in, ${ms}ms"
}
$second=Invoke-WebRequest @request
if ($second.StatusCode -ne 201 -or $second.Content -cne $first.Content) { throw 'Check-in replay mismatch' }
Write-Host "PASS delayed check-in, ${ms}ms, identical replay"
