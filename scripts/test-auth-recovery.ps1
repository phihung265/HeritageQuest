# Run in isolation. Pausing SQL affects all services in this test project.
param([Parameter(Mandatory)][ValidatePattern('^hq-[a-z0-9-]+-test$')][string]$Project)
$ErrorActionPreference='Stop'
$compose=@('compose','-p',$Project,'-f',(Join-Path $PSScriptRoot '../compose.yaml'))
$server=docker @compose ps -q sqlserver
if ($LASTEXITCODE -or !$server -or @($server).Count -ne 1) { throw 'Expected one running test database.' }
$volume=docker inspect $server --format '{{range .Mounts}}{{if eq .Destination "/var/opt/mssql"}}{{.Name}}{{end}}{{end}}'
if ($LASTEXITCODE -or $volume -cne "${Project}_heritage-data") { throw 'Expected a dedicated test volume.' }
$address=docker @compose port web 80 2>$null
if (!$address) { $address=docker @compose port gateway 8080 }
if ($LASTEXITCODE -or $address -notmatch '^127\.0\.0\.1:\d+$') { throw 'No local test endpoint found.' }
$root="http://$address/api/v1"
$client=@{'X-HQ-Auth'='1'}
function Test-AuthOutage([scriptblock]$request) {
    docker pause $server | Out-Null
    if ($LASTEXITCODE) { throw 'Could not pause the test database.' }
    try {
        $reply=& $request
        if ($reply.StatusCode -ne 503 -or ($reply.Content | ConvertFrom-Json).error.code -ne 'AUTH_UNAVAILABLE') {
            throw "Expected 503 AUTH_UNAVAILABLE, received HTTP $($reply.StatusCode)."
        }
    } finally {
        docker unpause $server | Out-Null
        if ($LASTEXITCODE) { throw 'Could not resume the test database.' }
    }
}

# Exercise a JDBC transaction on a warmed connection, independently of session verification.
$form=@{email="auth-$([Guid]::NewGuid())@example.com";password=[Guid]::NewGuid().ToString()}
$registration=($form+@{name='Test account'}) | ConvertTo-Json
$created=Invoke-RestMethod "$root/auth/register" -Method Post -Headers $client -ContentType 'application/json' -Body $registration -TimeoutSec 12
if (!$created.data.account.userId) { throw 'Expected a registered test account.' }
function Invoke-TestLogin {
    Invoke-WebRequest "$root/auth/login" -Method Post -Headers $client -ContentType 'application/json' -Body ($form | ConvertTo-Json) -SkipHttpErrorCheck -TimeoutSec 12
}
Test-AuthOutage { Invoke-TestLogin }
$login=Invoke-TestLogin
if ($login.StatusCode -ne 200 -or ($login.Content | ConvertFrom-Json).data.account.userId -ne $created.data.account.userId) {
    throw 'Login did not recover for the same account.'
}
Write-Host 'PASS login: 503 AUTH_UNAVAILABLE on stalled SQL, 200 for the same account after recovery.'

$session=Invoke-RestMethod "$root/auth/guest" -Method Post -Headers $client -SessionVariable browser -TimeoutSec 12
if (!$session.data.authenticated) { throw 'Expected a test guest.' }
$headers=@{Authorization="Bearer $($session.data.accessToken)"}
function Get-TestPlaces {
    Invoke-WebRequest "$root/pois" -Headers $headers -SkipHttpErrorCheck -TimeoutSec 10
}
try {
    if ((Get-TestPlaces).StatusCode -ne 200) { throw 'Expected POI access with a new session.' }
    Test-AuthOutage { Get-TestPlaces }
    if ((Get-TestPlaces).StatusCode -ne 200) { throw 'Session failed to recover after SQL resumed.' }
    Write-Host 'PASS existing session: 200, 503 AUTH_UNAVAILABLE on stalled SQL, 200 after recovery.'
} finally {
    $client['X-HQ-Session']=$session.data.sessionId
    $null=Invoke-RestMethod "$root/auth/logout" -Method Post -Headers $client -WebSession $browser -TimeoutSec 12
}
