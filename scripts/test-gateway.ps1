param([string]$BaseUrl='http://localhost:8080', [string]$UserId=('test-'+[Guid]::NewGuid().ToString('N')))
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Net.Http
$http=[Net.Http.HttpClient]::new()
$token=& "$PSScriptRoot/token.ps1" -UserId $UserId
$key=[Guid]::NewGuid().ToString()
$payload=@{tourId='tour-101';questId='quest-201';latitude=21.0285866;longitude=105.8358909;accuracy=4;capturedAt=[DateTimeOffset]::UtcNow.ToString('o')} | ConvertTo-Json
function Send-Visit($jwt,$body,$expected) {
    $request=[Net.Http.HttpRequestMessage]::new([Net.Http.HttpMethod]::Post,"$BaseUrl/api/v1/checkin/verify")
    if ($jwt) { $request.Headers.Add('Authorization',"Bearer $jwt") }
    $request.Headers.Add('X-User-Id','guest')
    $request.Headers.Add('X-User-Role','ADMIN')
    $request.Headers.Add('Idempotency-Key',$key)
    $request.Content=[Net.Http.StringContent]::new($body,[Text.Encoding]::UTF8,'application/json')
    $response=$http.SendAsync($request).GetAwaiter().GetResult()
    try {
        $text=$response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        if ([int]$response.StatusCode -ne $expected) { throw "Expected $expected, got $([int]$response.StatusCode) $text" }
        return $text
    } finally { $response.Dispose(); $request.Dispose() }
}
try {
    $null=Send-Visit '' $payload 401
    $null=Send-Visit 'bad.token.value' $payload 401
    $organizer=& "$PSScriptRoot/token.ps1" -UserId $UserId -Role ORGANIZER
    $null=Send-Visit $organizer $payload 403
    $headers = @{Authorization = "Bearer $token"}
    $tour = Invoke-RestMethod "$BaseUrl/api/v1/tours/tour-101" -Headers $headers
    if (!$tour.data.joined) {
        $null = Invoke-RestMethod "$BaseUrl/api/v1/tours/tour-101/join" -Headers $headers -Method Post
    }
    $demo=$payload|ConvertFrom-Json -AsHashtable
    $demo.source='demo'
    $null=Send-Visit $token ($demo|ConvertTo-Json) 400
    $first=Send-Visit $token $payload 201
    $second=Send-Visit $token $payload 201
    if ($first -cne $second) { throw 'Replay differs' }
    $id=($first | ConvertFrom-Json).data.checkInId
    Write-Host "PASS JWT, role, header overwrite, identical replay. Check-in $id"
    return $id
} finally { $http.Dispose() }
