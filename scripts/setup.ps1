$ErrorActionPreference = 'Stop'
$target = Join-Path $PSScriptRoot '../.env'
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
function New-LocalSecret {
    $bytes = New-Object byte[] 32
    $rng.GetBytes($bytes)
    'Hq9_' + [BitConverter]::ToString($bytes).Replace('-', '')
}
# CreateNew protects existing credentials across repeated runs.
$stream = [IO.File]::Open($target, 'CreateNew', 'Write', 'None')
try {
    $writer = [IO.StreamWriter]::new($stream)
    foreach ($name in 'MSSQL_SA_PASSWORD','CHECKIN_DB_PASSWORD','PROGRESS_DB_PASSWORD','JWT_SECRET') {
        $writer.WriteLine("$name=$(New-LocalSecret)")
    }
    $writer.Dispose()
} finally { $stream.Dispose(); $rng.Dispose() }
