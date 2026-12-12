param([string]$BaseUrl = 'http://localhost:8080')
$ErrorActionPreference = 'Stop'
$userId = 'progress-' + [Guid]::NewGuid().ToString('N')
$token = & "$PSScriptRoot/token.ps1" -UserId $userId
$checkInId = & "$PSScriptRoot/test-gateway.ps1" -BaseUrl $BaseUrl -UserId $userId
$deadline = [DateTimeOffset]::UtcNow.AddSeconds(60)
do {
    try {
        $response = Invoke-RestMethod "$BaseUrl/api/v1/progress/tours/tour-101" -Headers @{Authorization = "Bearer $token"}
    } catch {
        if ([int]$_.Exception.Response.StatusCode -ne 404) { throw }
        $response = $null
    }
    if ($response.success) {
        $quest = @($response.data.quests | Where-Object questId -eq 'quest-201')
        if ($response.data.completedQuests -eq 1 -and $quest.Count -eq 1 -and
            $quest[0].status -eq 'COMPLETED' -and $quest[0].earnedPoints -eq 50) {
            Write-Host "PASS Check-in $checkInId recorded once by Progress with 50 points"
            return
        }
    }
    Start-Sleep -Seconds 2
} while ([DateTimeOffset]::UtcNow -lt $deadline)
throw "Progress did not confirm quest-201 for check-in $checkInId within 60 seconds"
