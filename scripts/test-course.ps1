#Requires -Version 7.0
# Run the course acceptance path on a NEW project. Never target the student's data.
[CmdletBinding()]
param(
    [ValidateRange(1024,65535)][int]$Port=15183,
    [switch]$Recovery,
    [switch]$KeepRunning
)
$ErrorActionPreference='Stop'
$project='hq-course-'+[guid]::NewGuid().ToString('N').Substring(0,8)+'-test'
$stack=@('compose','-p',$project,'-f','compose.yaml','-f','compose.progress.yaml',
         '-f','compose.deploy.yaml','-f','compose.local-login.yaml','-f','compose.docs.yaml')
$base="http://127.0.0.1:$Port"
$oldPort=$env:HQ_WEB_PORT
$started=$false
Push-Location (Join-Path $PSScriptRoot '..')
try {
    if(!(Test-Path .env)){& ./scripts/setup.ps1}
    $env:HQ_WEB_PORT="$Port"
    Write-Host "QA $project $base"
    node scripts/check-contracts.cjs
    if($LASTEXITCODE){throw 'Invalid API contract'}
    $config=docker @stack config --format json | ConvertFrom-Json
    if($LASTEXITCODE){throw 'Cannot read Compose configuration'}
    $business='poi','tour','checkin','progress','reward-service'
    $expected=$business+@('gateway','web','sqlserver','db-init','progress-init')
    if(Compare-Object $expected $config.services.PSObject.Properties.Name){throw 'Unexpected service set'}
    foreach($name in $business){
        $context=$config.services.$name.build.context
        if(!$context -or [IO.Path]::GetFullPath($context) -ne (Resolve-Path $name).Path){
            throw "Expected a separate build context for $name"
        }
    }
    foreach($name in $expected){
        if($name -ne 'web' -and $config.services.$name.ports){throw "Unexpected host port on $name"}
    }
    foreach($name in 'gateway','checkin','poi','tour','progress'){
        foreach($var in $config.services.$name.environment.PSObject.Properties){
            if($var.Name -match '_URL$' -and $var.Name -ne 'DB_URL' -and
               $var.Value -notin 'http://poi:8081','http://tour:8082','http://checkin:8080','http://progress:8083','http://reward-service:8085'){
                throw "Unexpected endpoint for $name / $($var.Name). Use the default course configuration."
            }
        }
    }
    $volumes=docker volume ls -q --filter "name=$project"
    if($LASTEXITCODE -or $volumes){throw 'Cannot guarantee a new volume'}
    $existing=docker @stack ps -aq
    if($LASTEXITCODE -or $existing){throw 'Cannot guarantee a new test project'}
    $network=docker network ls -q --filter "label=com.docker.compose.project=$project"
    if($LASTEXITCODE -or $network){throw 'Cannot guarantee a new test network'}
    $started=$true
    docker @stack --parallel 1 up -d --build --wait --wait-timeout 300
    if($LASTEXITCODE){throw 'Course stack failed to start'}
    $address=docker @stack port web 80
    if($LASTEXITCODE -or $address -cne "127.0.0.1:$Port"){throw 'Wrong local endpoint'}
    $db=docker @stack ps -q sqlserver
    if($LASTEXITCODE -or !$db){throw 'No SQL instance'}
    $volume=docker inspect --format '{{range .Mounts}}{{if eq .Destination "/var/opt/mssql"}}{{.Name}}{{end}}{{end}}' $db
    if($LASTEXITCODE -or $volume -cne "${project}_heritage-data"){throw 'Wrong test volume'}
    Write-Host 'PASS five independent build contexts and a dedicated QA volume'
    node scripts/test-auth.cjs $project
    if($LASTEXITCODE){throw 'Account tests failed'}
    & ./scripts/test-journey.ps1 -BaseUrl $base
    & ./scripts/test-poi-management.ps1 -BaseUrl $base
    & ./scripts/test-authoring.ps1 -BaseUrl $base
    if($Recovery){
        & ./scripts/test-auth-recovery.ps1 -Project $project
        & ./scripts/test-reward-handoff.ps1 -Web -Project $project -Recovery
        & ./scripts/test-independence.ps1 -Project $project
    }
    Write-Host "PASS course acceptance $project"
} finally {
    try {
        if($started -and !$KeepRunning){
            # Each run has a unique project name. Release its subnet, keeping the named SQL volume.
            docker @stack down
            if($LASTEXITCODE){throw "Check QA project $project. Cleanup failed."}
        }
    } finally {
        $env:HQ_WEB_PORT=$oldPort
        Pop-Location
    }
}
