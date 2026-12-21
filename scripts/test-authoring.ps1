#Requires -Version 7.0
# Creates a published tour. Only run on an isolated development database.
param([Parameter(Mandatory)][string]$BaseUrl)
$ErrorActionPreference='Stop'
$id='edit-'+[guid]::NewGuid().ToString('N')
$owner=& "$PSScriptRoot/token.ps1" -UserId $id -Role ORGANIZER
$other=& "$PSScriptRoot/token.ps1" -UserId "other-$id" -Role ORGANIZER
$guest=& "$PSScriptRoot/token.ps1" -UserId "guest-$id"
function Invoke-CourseApi($jwt,$method,$path,$body=$null,$status=200,$code='') {
    $headers=@{Authorization="Bearer $jwt";'X-User-Role'='ADMIN'}
    if ($path -eq 'checkin/verify') { $headers['Idempotency-Key']=[guid]::NewGuid().ToString() }
    $config=@{Uri="$BaseUrl/api/v1/$path";Headers=$headers;Method=$method;TimeoutSec=20;SkipHttpErrorCheck=$true}
    if ($body) {
        $config.Body=$body|ConvertTo-Json -Depth 6 -Compress
        $config.ContentType='application/json; charset=utf-8'
    }
    $reply=Invoke-WebRequest @config
    $data=$reply.Content|ConvertFrom-Json
    if ($reply.StatusCode -ne $status -or ($code -and $data.error.code -ne $code) -or
        $data.success -ne ($status -lt 400)) {throw "$method $path expected $status $code. $($reply.Content)"}
    return $data.data
}
$point=@{poiId=$id;name='Thử nghiệm';description='Sân';latitude=21.0285866;longitude=105.8358909;
    geofenceRadius=50;status='ACTIVE';story='Bài đọc bí mật';imageUrl='/images/poi-001.jpg'}
$saved=Invoke-CourseApi $owner POST pois $point 201
$view=Invoke-CourseApi $guest GET "pois/$id"
if (!$saved.contentId -or $view.story -or $view.imageUrl -ne $point.imageUrl) {throw 'Media visibility'}
$null=Invoke-CourseApi $guest GET "pois/$id/content" $null 403 CONTENT_LOCKED
$null=Invoke-CourseApi $owner DELETE "pois/$id`?revision=1"
$null=Invoke-CourseApi $guest GET "pois/$id" $null 404
if ($id -in (Invoke-CourseApi $guest GET pois).poiId) { throw 'Hidden point leaked' }
$admin='tours/admin'
$null=Invoke-CourseApi $guest GET $admin $null 403
$first=@{poiId=$id;expectedPoints=12}
$last=@{poiId='poi-003';expectedPoints=13}
$draft=@{name="Kiểm thử $id";quests=@()}
$empty=Invoke-CourseApi $owner POST $admin $draft 201
$path="$admin/$($empty.tourId)"
$null=Invoke-CourseApi $owner POST "$path/publish?revision=1" $null 422 EMPTY_TOUR
$null=Invoke-CourseApi $owner DELETE "$path`?revision=1"
if ($empty.tourId -in (Invoke-CourseApi $owner GET $admin).tourId) {throw 'Archived draft listed'}
$draft.quests=@($first,$first)
$null=Invoke-CourseApi $owner POST $admin $draft 422 DUPLICATE_POI
$draft.quests=@($last,$first)
$tour=Invoke-CourseApi $owner POST $admin $draft 201
$path="$admin/$($tour.tourId)"
$public="tours/$($tour.tourId)"
$null=Invoke-CourseApi $guest GET $public $null 404
$null=Invoke-CourseApi $guest GET "$public/quests" $null 404
$null=Invoke-CourseApi $guest POST "$public/join" $null 404
$draft.revision=1
$draft.quests=@($first,$last)
$null=Invoke-CourseApi $other PUT $path $draft 403
$updated=Invoke-CourseApi $owner PUT $path $draft
if ($updated.quests[0].poiId -ne $id -or $updated.revision -ne 2) {throw 'Invalid order'}
$null=Invoke-CourseApi $owner PUT $path $draft 409 STALE_REVISION
$null=Invoke-CourseApi $owner POST "$path/publish?revision=2" $null 422 POI_UNAVAILABLE
$point.revision=2
$point.hidden=$false
$null=Invoke-CourseApi $owner PUT "pois/$id" $point
$published=Invoke-CourseApi $owner POST "$path/publish?revision=2"
$null=Invoke-CourseApi $owner DELETE "$path`?revision=3" $null 409 TOUR_LOCKED
$route=Invoke-CourseApi $guest GET $public
if ($route.status -ne 'NOT_STARTED' -or $route.quests.Count -ne 2) {throw 'Invalid publication'}
$ordered=Invoke-CourseApi $guest GET "$public/quests"
if ($ordered.Count -ne 2 -or $ordered[0].poiId -ne $id -or $ordered[1].expectedPoints -ne 13) {throw 'Quest list'}
if ($tour.tourId -in (Invoke-CourseApi $guest GET 'tours/mine').tourId) {throw 'Not yet joined'}
$null=Invoke-CourseApi $guest POST "$public/join"
if ($tour.tourId -notin (Invoke-CourseApi $guest GET 'tours/mine').tourId) {throw 'Joined tour missing'}
if ($tour.tourId -in (Invoke-CourseApi $other GET 'tours/mine').tourId) {throw 'Other user saw membership'}
$total=0
foreach ($q in $route.quests) {
    $poi=Invoke-CourseApi $guest GET "pois/$($q.poiId)"
    $check=@{tourId=$tour.tourId;questId=$q.questId;latitude=$poi.latitude;longitude=$poi.longitude;
        accuracy=5;capturedAt=[DateTimeOffset]::UtcNow.ToString('o')}
    $null=Invoke-CourseApi $guest POST 'checkin/verify' $check 201
    $total+=$q.expectedPoints
    $deadline=[DateTimeOffset]::UtcNow.AddSeconds(60)
    do {
        Start-Sleep -Seconds 2
        $state=Invoke-CourseApi $guest GET $public
        $reward=Invoke-CourseApi $guest GET 'rewards/me'
        if ($q.questId -in $state.completed -and $reward.totalPoints -eq $total) {break}
        if ([DateTimeOffset]::UtcNow -ge $deadline) {throw "Sync timeout $public $total"}
    } while ($true)
    if ($total -eq 12 -and ($state.progressPercent -ne 50 -or $state.status -ne 'IN_PROGRESS')) {throw 'Halfway'}
    $content=Invoke-CourseApi $guest GET "pois/$($q.poiId)/content"
    if (!$content.story -or ($total -eq 12 -and $content.story -ne $point.story)) {throw 'Missing story'}
}
if ($state.status -ne 'COMPLETED' -or $state.progressPercent -ne 100 -or $total -ne 25) {throw 'Completion'}
Write-Host "PASS $public, visibility, role, owner, revision, archive, order, publish, unlock, 0/50/100%, 25 points"

# A second tour can grant points at the same POI, but must not unlock its story twice.
$copy=Invoke-CourseApi $owner POST $admin @{name="Bản sao $id";quests=@($first)} 201
$copyId=$copy.tourId
$null=Invoke-CourseApi $owner POST "$admin/$copyId/publish?revision=1"
$null=Invoke-CourseApi $guest POST "tours/$copyId/join"
$stop=(Invoke-CourseApi $guest GET "tours/$copyId").quests[0]
$visit=@{tourId=$copyId;questId=$stop.questId;latitude=$point.latitude;longitude=$point.longitude;
    accuracy=5;capturedAt=[DateTimeOffset]::UtcNow.ToString('o')}
$null=Invoke-CourseApi $guest POST 'checkin/verify' $visit 201
$deadline=[DateTimeOffset]::UtcNow.AddSeconds(60)
do {
    Start-Sleep -Seconds 2
    $state=Invoke-CourseApi $guest GET "tours/$copyId"
    $reward=Invoke-CourseApi $guest GET 'rewards/me'
    if ($state.status -eq 'COMPLETED' -and $reward.totalPoints -eq 37) {break}
    if ([DateTimeOffset]::UtcNow -ge $deadline) {throw 'Shared stop did not grant separate progress and points'}
} while ($true)
$library='progress/unlocked-content'
$story=@(Invoke-CourseApi $guest GET $library | Where-Object contentId -eq $saved.contentId)
$filtered=Invoke-CourseApi $guest GET "$library`?tourId=$copyId"
if ($story.Count -ne 1 -or $story[0].tourId -ne $tour.tourId -or $saved.contentId -in $filtered.contentId) {
    throw 'Expected one reading attributed to the first tour'
}
Write-Host 'PASS shared stop, one reading attributed to first tour, both tours completed and 37 points'
