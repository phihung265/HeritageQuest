param([switch]$Recovery, [switch]$Web,[string]$Project='heritagequest-web')
$ErrorActionPreference = 'Stop'
if ($Recovery -and (!$Web -or $Project -cnotmatch '^hq-[a-z0-9-]+-test$')) {
    throw 'Recovery stops Reward. Use -Web with an isolated hq-...-test project.'
}
$compose = @('compose','-f','compose.yaml','-f','compose.progress.yaml')
if ($Web) {
    $compose += @('-p',$Project,'-f','compose.deploy.yaml')
    $address = docker @compose port web 80
} else {
    $address = docker @compose port gateway 8080
}
if ($LASTEXITCODE -or !$address) { throw 'Start the integrated stack first.' }
$base = "http://$address"
$userId = 'reward-' + [Guid]::NewGuid().ToString('N')
$headers = @{ Authorization = 'Bearer ' + (& "$PSScriptRoot/token.ps1" -UserId $userId) }

function Wait-ProgressEvent($event, $seconds) {
    $deadline = [DateTimeOffset]::UtcNow.AddSeconds($seconds)
    do {
        $history = Invoke-RestMethod "$base/api/v1/progress/history" -Headers $headers
        if ($event -in $history.data.items.eventType) { return }
        Start-Sleep -Seconds 3
    } while ([DateTimeOffset]::UtcNow -lt $deadline)
    throw "Missing $event for $userId"
}

$before = Invoke-RestMethod "$base/api/v1/rewards/me" -Headers $headers
if (!$before.success -or $before.data.totalPoints -ne 0) { throw 'Expected a fresh Reward account' }
if ($Recovery) {
    $sql=docker @compose ps -q sqlserver
    if ($LASTEXITCODE -or !$sql -or $address -notmatch '^127\.0\.0\.1:\d+$') { throw 'Expected an isolated local endpoint.' }
    $volume=docker inspect --format '{{range .Mounts}}{{if eq .Destination "/var/opt/mssql"}}{{.Name}}{{end}}{{end}}' $sql
    if ($LASTEXITCODE -or $volume -cne "${Project}_heritage-data") { throw 'Expected a dedicated test volume.' }
    $rewardUrl = docker @compose exec -T progress printenv REWARD_SERVICE_URL
    if ($LASTEXITCODE -or $rewardUrl -ne 'http://reward-service:8085') {
        throw 'Recovery requires Progress to use the Reward service in this Compose project.'
    }
    $rewardId=docker @compose ps -q reward-service
    if ($LASTEXITCODE -or !$rewardId -or @($rewardId).Count -ne 1) { throw 'Expected one running Reward.' }
    docker stop $rewardId | Out-Null
    if ($LASTEXITCODE) { throw 'Could not stop Reward' }
}
try {
    $id = & "$PSScriptRoot/test-gateway.ps1" -BaseUrl $base -UserId $userId
    if ($Recovery) { Wait-ProgressEvent 'REWARD_FAILED' 60 }
} finally {
    if ($Recovery) {
        docker start $rewardId | Out-Null
        if ($LASTEXITCODE) { throw 'Could not restart Reward' }
    }
}
Wait-ProgressEvent 'REWARD_GRANTED' 390
$summary = Invoke-RestMethod "$base/api/v1/rewards/me" -Headers $headers
if (!$summary.success -or $summary.data.userId -ne $userId -or $summary.data.totalPoints -ne 50) {
    throw "Expected 50 points for $userId after replay"
}
Write-Host "PASS check-in $id, user $userId, 50 Reward points"
