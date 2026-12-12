$ErrorActionPreference = 'Stop'
$target = Join-Path $PSScriptRoot '../.env'
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
function New-LocalSecret {
    $bytes = New-Object byte[] 32
    $rng.GetBytes($bytes)
    'Hq9_' + [BitConverter]::ToString($bytes).Replace('-', '')
}
if (Test-Path -LiteralPath $target) {
    try {
        foreach ($name in 'PROGRESS_DB_PASSWORD','REWARD_DB_PASSWORD') {
            if (-not (Select-String -LiteralPath $target -Pattern "^$name=" -Quiet)) {
                Add-Content -LiteralPath $target -Value ([string][char]10 + "$name=$(New-LocalSecret)")
            }
        }
    } finally { $rng.Dispose() }
    return
}
$stream = [IO.File]::Open($target, 'CreateNew', 'Write', 'None')
try {
    $writer = [IO.StreamWriter]::new($stream)
    foreach ($name in 'MSSQL_SA_PASSWORD','CHECKIN_DB_PASSWORD','PROGRESS_DB_PASSWORD','JWT_SECRET','REWARD_DB_PASSWORD') {
        $writer.WriteLine("$name=$(New-LocalSecret)")
    }
    $writer.Dispose()
} finally { $stream.Dispose(); $rng.Dispose() }
