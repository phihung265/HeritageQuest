param([string]$Target = (Join-Path $PSScriptRoot '../.env'))
$ErrorActionPreference = 'Stop'
$target = [IO.Path]::GetFullPath($Target)
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
function New-LocalSecret {
    $bytes = New-Object byte[] 32
    $rng.GetBytes($bytes)
    'Hq9_' + [BitConverter]::ToString($bytes).Replace('-', '')
}
$names = 'MSSQL_SA_PASSWORD','CHECKIN_DB_PASSWORD','PROGRESS_DB_PASSWORD','JWT_SECRET',
         'REWARD_DB_PASSWORD','POI_DB_PASSWORD','TOUR_DB_PASSWORD','AUTH_DB_PASSWORD'
try {
    $exists = Test-Path -LiteralPath $target
    $original = if ($exists) { [IO.File]::ReadAllText($target) } else { '' }
    $content = $original
    foreach ($name in $names) {
        if ($content -match "(?m)^$name=[ \t]*\r?$") {
            $content = $content -replace "(?m)^$name=[ \t]*(?=\r?$)", "$name=$(New-LocalSecret)"
        } elseif ($content -notmatch "(?m)^$name=") {
            if ($content -and !$content.EndsWith([char]10)) { $content += [char]10 }
            $content += "$name=$(New-LocalSecret)" + [char]10
        }
    }
    if ($content -cne $original) {
        [IO.File]::WriteAllText($target, $content, [Text.UTF8Encoding]::new($false))
    }
} finally { $rng.Dispose() }
