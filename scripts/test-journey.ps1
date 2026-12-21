param([string]$BaseUrl='http://localhost:5180')
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Net.Http
$http=[Net.Http.HttpClient]::new()
$http.Timeout=[TimeSpan]::FromSeconds(15)
$userId='journey-'+[guid]::NewGuid().ToString('N')
$token=& "$PSScriptRoot/token.ps1" -UserId $userId
$other=& "$PSScriptRoot/token.ps1" -UserId $userId.ToUpperInvariant()
function Invoke-JourneyApi($path,$method='GET',$body=$null,$status=200,$code='',$key='',$jwt=$token) {
    $request=[Net.Http.HttpRequestMessage]::new([Net.Http.HttpMethod]::new($method),"$BaseUrl/api/v1/$path")
    $request.Headers.Add('Authorization',"Bearer $jwt")
    if ($key) { $request.Headers.Add('Idempotency-Key',"$key") }
    if ($body) {
        $request.Content=[Net.Http.StringContent]::new(($body|ConvertTo-Json -Compress),[Text.Encoding]::UTF8,'application/json')
    }
    $response=$http.SendAsync($request).GetAwaiter().GetResult()
    try {
        $text=$response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        $obj=$text | ConvertFrom-Json
        if ([int]$response.StatusCode -ne $status -or ($code -and $obj.error.code -ne $code) -or
            $obj.success -ne ($status -lt 400)) {
            throw "$path expected $status $code, got $([int]$response.StatusCode) $text"
        }
        return $obj.data
    } finally { $response.Dispose(); $request.Dispose() }
}

try {
    $tours=Invoke-JourneyApi 'tours' | Where-Object { $_.tourId -in @('tour-101','tour-102','tour-103') }
    $points=Invoke-JourneyApi 'pois'
    if ($tours.Count -ne 3 -or $points.Count -lt 10 -or @($points | Where-Object story).Count) {
        throw 'Unexpected tour/POI list or exposed story'
    }
    $null=Invoke-JourneyApi 'pois/unknown' GET $null 404 NOT_FOUND
    $null=Invoke-JourneyApi 'pois' POST @{} 403 FORBIDDEN
    $total=0
    $quests=@{'tour-101'=4;'tour-102'=3;'tour-103'=2}
    $scores=@{'tour-101'=180;'tour-102'=140;'tour-103'=90}
    $receipts=[Collections.Generic.HashSet[string]]::new()
    foreach ($tour in $tours) {
        $path="tours/$($tour.tourId)"
        $route=Invoke-JourneyApi $path
        if ($route.quests.Count -ne $quests[$tour.tourId]) { throw "Unexpected quest count on $path" }
        $prior=$total
        if ($route.joined) { throw 'Expected a fresh account' }
        $body=@{tourId=$tour.tourId;questId=$route.quests[0].questId;latitude=0;longitude=0;accuracy=5;
                capturedAt=[DateTimeOffset]::UtcNow.ToString('o')}
        $check='checkin/verify'
        $null=Invoke-JourneyApi $check POST $body 403 NOT_PARTICIPANT ([guid]::NewGuid())
        $null=Invoke-JourneyApi "$path/join" POST
        $null=Invoke-JourneyApi "$path/join" POST
        $body.questId=$route.quests[1].questId
        $null=Invoke-JourneyApi $check POST $body 422 QUEST_OUT_OF_ORDER ([guid]::NewGuid())
        $body.questId=$route.quests[0].questId
        $null=Invoke-JourneyApi $check POST $body 422 GEOFENCE_OUT_OF_RANGE ([guid]::NewGuid())
        foreach ($quest in $route.quests) {
            $poi=$points | Where-Object poiId -eq $quest.poiId
            $content="pois/$($quest.poiId)/content"
            $null=Invoke-JourneyApi $content GET $null 403 CONTENT_LOCKED
            $body.questId=$quest.questId
            $body.latitude=$poi.latitude
            $body.longitude=$poi.longitude
            $body.capturedAt=[DateTimeOffset]::UtcNow.ToString('o')
            $key=[guid]::NewGuid()
            $first=Invoke-JourneyApi $check POST $body 201 '' $key
            $replay=Invoke-JourneyApi $check POST $body 201 '' $key
            if (!$first.checkInId -or $replay.checkInId -ne $first.checkInId) { throw 'Replay mismatch' }
            if (!$receipts.Add($first.checkInId)) { throw 'Receipt shared across quests' }
            $total+=$quest.expectedPoints
            $deadline=[DateTimeOffset]::UtcNow.AddSeconds(60)
            do {
                Start-Sleep -Seconds 3
                $progress=Invoke-JourneyApi $path
                $reward=Invoke-JourneyApi 'rewards/me'
                if ($quest.questId -in $progress.completed -and $reward.totalPoints -eq $total) { break }
                if ([DateTimeOffset]::UtcNow -ge $deadline) { throw "Sync timeout for $($quest.questId), expected $total points" }
            } while ($true)
            $article=Invoke-JourneyApi $content
            if (!$article.story -or $article.contentId -ne $poi.contentId) { throw 'Missing unlocked content' }
            $null=Invoke-JourneyApi $content GET $null 403 CONTENT_LOCKED '' $other
            $null=Invoke-JourneyApi $check POST $body 409 QUEST_COMPLETED ([guid]::NewGuid())
        }
        $detail=Invoke-JourneyApi "progress/$path"
        $unlocked=Invoke-JourneyApi "progress/unlocked-content?tourId=$($tour.tourId)"
        if ($total-$prior -ne $scores[$tour.tourId] -or
            $detail.progressPercent -ne 100 -or $detail.status -ne 'COMPLETED' -or
            $unlocked.Count -ne ($route.quests.Count+1) -or 'MASTER_EXPLORER' -notin $reward.badges.code) { throw "Incomplete $path" }
        Write-Host "PASS $path 100%, $($unlocked.Count) unlocks, cumulative $total points"
    }
    if ($total -ne 410) { throw 'Unexpected total points' }
    if ($receipts.Count -ne 9) { throw 'Expected nine distinct check-ins' }
    $expectedBadges='FIRST_DISCOVERY','HERITAGE_EXPLORER','MASTER_EXPLORER'
    if (Compare-Object $expectedBadges @($reward.badges.code) -CaseSensitive) { throw 'Unexpected badge set' }
    Write-Host "PASS $userId, 9 quests, replay, ordering, case-sensitive unlocks and $($reward.badges.Count) badges"
} finally { $http.Dispose() }
