$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$compose = @('compose', '-p', 'heritagequest-web', '-f', 'compose.yaml',
             '-f', 'compose.progress.yaml', '-f', 'compose.deploy.yaml')
$previousOrigin = $env:HQ_WEB_ORIGIN
Push-Location $root
try {
    & "$PSScriptRoot/setup.ps1"
    $json = docker @compose --profile https config --format json
    if ($LASTEXITCODE) { throw 'Docker Compose could not load the deployment configuration.' }
    $config = ($json -join "`n") | ConvertFrom-Json
    $domain = $config.services.edge.environment.HQ_DOMAIN
    $port = $config.services.web.ports[0].published
    $url = "http://localhost:$port"
    if ($domain -ne 'localhost') {
        if ([Uri]::CheckHostName($domain) -ne 'Dns' -or !$domain.Contains('.')) {
            throw 'Set HQ_DOMAIN to a DNS hostname without scheme, path or port.'
        }
        $url = "https://$domain"
        $compose += @('--profile', 'https')
    } else {
        $compose += @('-f', 'compose.local-login.yaml')
        $edge = docker @compose --profile https ps --status running -q edge
        if ($LASTEXITCODE) { throw 'Could not inspect the deployment.' }
        if ($edge) {
            docker @compose --profile https stop edge
            if ($LASTEXITCODE) { throw 'Could not switch the deployment to localhost.' }
        }
    }
    $env:HQ_WEB_ORIGIN = $url
    # Retire fixture containers left running by older web deployments.
    if ($config.services.checkin.environment.TOUR_URL -eq 'http://tour:8082' -and
        $config.services.checkin.environment.POI_URL -eq 'http://poi:8081') {
        docker @compose --profile fixture stop fixtures progress-fixture
        if ($LASTEXITCODE) { throw 'Could not stop legacy fixtures.' }
    }
    docker @compose up -d --build
    if ($LASTEXITCODE) { throw 'Docker Compose deployment failed.' }

    $token = & "$PSScriptRoot/token.ps1" -UserId 'deploy-health'
    $headers = @{Authorization = "Bearer $token"; Origin = $url}
    $deadline = [DateTimeOffset]::UtcNow.AddMinutes(4)
    do {
        try {
            $page = Invoke-WebRequest -UseBasicParsing -Uri "$url/" -TimeoutSec 8
            if ($page.Content -notmatch 'id="root"') { throw 'Unexpected web page.' }
            $auth = Invoke-RestMethod "$url/api/v1/auth/refresh" -Method Post -Headers @{'X-HQ-Auth'='1';Origin=$url} -TimeoutSec 8
            if (!$auth.success -or $auth.data.authenticated -ne $false) { throw 'Gateway account module not ready.' }
            foreach ($route in 'pois','tours','tours/tour-101','progress/tours','rewards/me') {
                $reply = Invoke-RestMethod "$url/api/v1/$route" -Headers $headers -TimeoutSec 8
                if ($reply.success -ne $true) { throw "Unexpected response from $route." }
                if ($route -eq 'pois') {
                    # An editor may have hidden the first seed. Probe a currently visible POI.
                    $poiId = $reply.data | Select-Object -First 1 -ExpandProperty poiId
                    if (!$poiId) { throw 'No visible POI to verify.' }
                    $detail = Invoke-RestMethod "$url/api/v1/pois/$([Uri]::EscapeDataString($poiId))" -Headers $headers -TimeoutSec 8
                    if ($detail.success -ne $true -or $detail.data.poiId -cne $poiId -or $detail.data.hidden) {
                        throw 'POI list and detail do not match.'
                    }
                }
                if ($route -eq 'tours' -and 'tour-101' -notin $reply.data.tourId) { throw 'Missing first tour.' }
            }
            # The verification endpoint only accepts POST. Probe routing without creating a visit.
            try {
                $null = Invoke-WebRequest -UseBasicParsing "$url/api/v1/checkin/verify" -Headers $headers -TimeoutSec 8
                throw 'Unexpected GET response from Check-in.'
            } catch {
                if ([int]$_.Exception.Response.StatusCode -ne 405) { throw }
            }
            # Retire only the former account process after Gateway passes all checks.
            $legacy = docker ps -q --filter 'label=com.docker.compose.project=heritagequest-web' --filter 'label=com.docker.compose.service=auth'
            if ($LASTEXITCODE) { throw 'Cannot check legacy account containers.' }
            foreach ($id in $legacy) {
                docker stop $id | Out-Null
                if ($LASTEXITCODE) { throw 'Cannot stop legacy account container.' }
            }
            Write-Host "HeritageQuest is ready at $url"
            return
        } catch {
            $reason = $_.Exception.Message
            Start-Sleep -Seconds 3
        }
    } while ([DateTimeOffset]::UtcNow -lt $deadline)
    throw "Web deployment started, but verification at $url failed. $reason"
} finally {
    $env:HQ_WEB_ORIGIN = $previousOrigin
    Pop-Location
}
