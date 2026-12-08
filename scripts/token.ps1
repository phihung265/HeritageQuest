param(
    [ValidatePattern('^[A-Za-z0-9_-]{1,128}$')][string]$UserId = 'usr-888',
    [ValidateSet('TOURIST','ORGANIZER','ADMIN')][string]$Role = 'TOURIST'
)
$ErrorActionPreference = 'Stop'
$secret = $env:JWT_SECRET
if (!$secret) {
    $line = Get-Content (Join-Path $PSScriptRoot '../.env') | Where-Object { $_ -match '^JWT_SECRET=' }
    $secret = $line.Substring(11)
}
function Base64Url([byte[]]$bytes) {
    [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+','-').Replace('/','_')
}
function EncodeJson($value) {
    Base64Url ([Text.Encoding]::UTF8.GetBytes(($value | ConvertTo-Json -Compress)))
}
$now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$header = EncodeJson @{alg='HS256';typ='JWT'}
$claims = EncodeJson @{iss='heritagequest';aud='heritagequest-api';sub=$UserId;role=$Role;iat=$now;exp=($now+3600)}
$unsigned = "$header.$claims"
$hmac = [Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($secret))
try { "$unsigned.$(Base64Url ($hmac.ComputeHash([Text.Encoding]::ASCII.GetBytes($unsigned))))" }
finally { $hmac.Dispose() }
