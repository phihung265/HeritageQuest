#Requires -Version 7.0
# Writes a unique, inactive test point. Run against a disposable demo database.
param([Parameter(Mandatory)][string]$BaseUrl)
$ErrorActionPreference='Stop'
$id='poi-test-'+[guid]::NewGuid().ToString('N')
$owner=& "$PSScriptRoot/token.ps1" -Role ORGANIZER -UserId $id
$organizer=& "$PSScriptRoot/token.ps1" -Role ORGANIZER -UserId "other-$id"
$admin=& "$PSScriptRoot/token.ps1" -Role ADMIN -UserId "admin-$id"
$visitor=& "$PSScriptRoot/token.ps1" -UserId "tourist-$id"

function Test-PointResponse($token,$method,$path,$body,$expected) {
    $params=@{
        Uri="$BaseUrl/api/v1/pois$path"; Headers=@{Authorization="Bearer $token";'X-User-Role'='ADMIN'}
        Method=$method; SkipHttpErrorCheck=$true; TimeoutSec=15
    }
    if ($body) {
        $params.Body=$body|ConvertTo-Json -Compress
        $params.ContentType='application/json; charset=utf-8'
    }
    $result=Invoke-WebRequest @params
    if ([int]$result.StatusCode -ne $expected) { throw "$method $path expected $expected, got $($result.Content)" }
    return ($result.Content|ConvertFrom-Json).data
}
$point=@{poiId=$id;name='Cổng thử nghiệm';description='Kiểm tra quyền sửa';latitude=21.02;longitude=105.83;
    geofenceRadius=0;status='INACTIVE'}
$null=Test-PointResponse $owner POST '' $point 400
$point.geofenceRadius=30
$null=Test-PointResponse $visitor POST '' $point 403
$created=Test-PointResponse $owner POST '' $point 201
if ($created.name -cne $point.name -or $created.ownerId -cne $id) { throw 'Invalid owner or name' }
$null=Test-PointResponse $owner POST '' $point 409
$point.revision=$created.revision
$point.geofenceRadius=45
$null=Test-PointResponse $organizer PUT "/$id" $point 403
$saved=Test-PointResponse $owner PUT "/$id" $point 200
$null=Test-PointResponse $owner PUT "/$id" $point 409
$point.revision=$saved.revision
$point.geofenceRadius=55
$null=Test-PointResponse $admin PUT "/$id" $point 200
$view=Test-PointResponse $visitor GET "/$id" $null 200
if ($view.ownerId -or $view.geofenceRadius -ne 55 -or $view.status -ne 'INACTIVE') { throw 'Invalid public view' }
Write-Host "PASS $id, Unicode, validation, role, ownership, duplicate ID, revision conflict and admin edit."
