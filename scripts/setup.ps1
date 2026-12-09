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
        if (-not (Select-String -LiteralPath $target -Pattern '^REWARD_DB_PASSWORD=' -Quiet)) {
            Add-Content -LiteralPath $target -Value ([string][char]10 + "REWARD_DB_PASSWORD=$(New-LocalSecret)")
        }
    } finally { $rng.Dispose() }
    return
}
$stream = [IO.File]::Open($target, 'CreateNew', 'Write', 'None')
try {
    $writer = [IO.StreamWriter]::new($stream)
    foreach ($name in 'MSSQL_SA_PASSWORD','CHECKIN_DB_PASSWORD','JWT_SECRET','REWARD_DB_PASSWORD') {
        $writer.WriteLine("$name=$(New-LocalSecret)")
    }
    $writer.Dispose()
} finally { $stream.Dispose(); $rng.Dispose() }
