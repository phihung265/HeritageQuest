#Requires -Version 7.0
# Intentionally stops one application at a time, only on a disposable loopback stack.
[CmdletBinding()]
param([Parameter(Mandatory)][ValidatePattern('^hq-[a-z0-9-]+-test$')][string]$Project)
$ErrorActionPreference='Stop'
$routes=[ordered]@{
    poi='pois'
    tour='tours'
    checkin='checkin/verify'
    progress='progress/tours'
    'reward-service'='rewards/me'
}
function Get-TestContainer([string]$Service) {
    $ids=@(docker ps -q --no-trunc --filter "label=com.docker.compose.project=$Project" --filter "label=com.docker.compose.service=$Service")
    if($LASTEXITCODE -or $ids.Count -ne 1){throw "Expected one running $Service on $Project"}
    return $ids[0]
}
# Verify each SQL login against all five business databases and Gateway Auth.
$sqlId=Get-TestContainer sqlserver
$mount=docker inspect --format '{{range .Mounts}}{{if eq .Destination "/var/opt/mssql"}}{{.Name}}{{end}}{{end}}' $sqlId
if($LASTEXITCODE -or $mount -cne "${Project}_heritage-data"){throw 'Dedicated QA volume required'}
$owners=[ordered]@{hq_poi='HQ_POIContent';hq_tour='HQ_TourQuest';hq_checkin='HQ_CheckIn';hq_progress='heritage_progress';hq_reward='HQ_Reward';hq_auth='HQ_Auth'}
$checks=foreach($login in $owners.Keys){
    "EXECUTE AS LOGIN = N'$login';"
    foreach($db in $owners.Values){
        $allowed=[int]($owners[$login] -eq $db)
        "IF ISNULL(HAS_DBACCESS(N'$db'),-1) <> $allowed THROW 51001, 'Unexpected access $login to $db', 1;"
    }
    'REVERT;'
}
$checks -join "`n" | docker exec -i $sqlId bash -c 'SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -U sa -C -b -t 15'
if($LASTEXITCODE){throw 'SQL ownership failed'}
Write-Host 'PASS 6 SQL logins, 6 allowed and 30 denied database access checks'
$address=docker port (Get-TestContainer web) 80/tcp
if($LASTEXITCODE -or @($address).Count -ne 1 -or $address -notmatch '^127\.0\.0\.1:\d+$'){throw 'QA requires one loopback port'}
$headers=@{Authorization='Bearer '+(& "$PSScriptRoot/token.ps1" -UserId ('isolation-'+[guid]::NewGuid().ToString('N')))}
$containers=@{}
$images=@{}
function Test-Endpoint([string]$Service,[switch]$Offline) {
    # Check-in accepts POST only. GET probes routing without creating any receipts.
    $r=Invoke-WebRequest -Uri "http://$address/api/v1/$($routes[$Service])" -Headers $headers -TimeoutSec 12 -SkipHttpErrorCheck
    $body=$r.Content | ConvertFrom-Json
    if($Offline){
        return $r.StatusCode -in 502,503 -and $body.success -eq $false -and $body.error.code -eq "GATEWAY_$($r.StatusCode)"
    }
    if($Service -eq 'checkin'){return $r.StatusCode -eq 405}
    return $r.StatusCode -eq 200 -and $body.success -eq $true
}
foreach($name in $routes.Keys){
    $id=Get-TestContainer $name
    $containers[$name]=$id
    $image=docker inspect --format '{{.Image}}' $id
    if($LASTEXITCODE -or !$image -or $images.ContainsKey($image)){throw "Missing or shared image for $name"}
    $images[$image]=$name
    if(!(Test-Endpoint $name)){throw "Baseline failed for $name"}
}
foreach($name in $routes.Keys){
    $id=$containers[$name]
    try {
        docker stop --time 20 $id |Out-Null
        if($LASTEXITCODE){throw "Cannot stop $name"}
        if(!(Test-Endpoint $name -Offline)){throw "Missing gateway error when $name stopped"}
        foreach($other in $routes.Keys){
            if($other -ne $name -and !(Test-Endpoint $other)){throw "$other read failed while $name stopped"}
        }
    }finally{
        docker start $id |Out-Null
        if($LASTEXITCODE){throw "Cannot restart $name"}
    }
    $until=[DateTime]::UtcNow.AddMinutes(3)
    do{
        Start-Sleep -Seconds 2
        $ready=Test-Endpoint $name
    }while(!$ready -and [DateTime]::UtcNow -lt $until)
    if(!$ready){throw "$name did not recover"}
    foreach($other in $routes.Keys){
        if((Get-TestContainer $other) -ne $containers[$other] -or !(Test-Endpoint $other)){throw "Unexpected state of $other after $name resumed"}
    }
    Write-Host "PASS $name stopped, four other routes available, recovered on same container"
}
