#Requires -Version 7.0
# Run as the Windows user who owns this Wrangler login. Do not log export URLs.
[CmdletBinding(DefaultParameterSetName='Capture')]
param(
  [Parameter(Mandatory,ParameterSetName='Capture')][string]$Directory,
  [Parameter(Mandatory,ParameterSetName='Verify')][string]$VerifyFile
)
$ErrorActionPreference='Stop'
if(!$IsWindows){throw 'DPAPI requires Windows. Use wrangler d1 export and an encrypted vault on other platforms.'}
$repo=[IO.Path]::GetFullPath("$PSScriptRoot/../")
$edge=Join-Path $repo 'edge'
$wr=Join-Path $edge 'node_modules/.bin/wrangler.cmd'
function Test-Dump([byte[]]$Bytes){
    # Send the SQL through stdin. Never store the restored DB on disk or log row contents.
    $start=[Diagnostics.ProcessStartInfo]::new('node')
    $start.UseShellExecute=$false
    $start.RedirectStandardInput=$true
    $start.RedirectStandardError=$true
    $start.ArgumentList.Add((Join-Path $PSScriptRoot 'verify-d1.cjs'))
    $proc=[Diagnostics.Process]::Start($start)
    try {
        $proc.StandardInput.BaseStream.Write($Bytes,0,$Bytes.Length)
        $proc.StandardInput.Close()
        $proc.WaitForExit()
        if($proc.ExitCode){throw 'Cannot verify export. Require Node 22.23+ and an intact D1 dump.'}
    } finally {$proc.Dispose()}
}
function Read-Archive([string]$Path){
    $payload=[IO.File]::ReadAllBytes($Path)
    $decoded=[Security.Cryptography.ProtectedData]::Unprotect($payload,$null,'CurrentUser')
    return ,$decoded
}
if($PSCmdlet.ParameterSetName -eq 'Verify'){
    Test-Dump (Read-Archive ([IO.Path]::GetFullPath($VerifyFile)))
    return
}
$root=[IO.Path]::GetFullPath($Directory)
if(($root+[IO.Path]::DirectorySeparatorChar).StartsWith($repo,[StringComparison]::OrdinalIgnoreCase)){throw 'Use an encrypted private destination outside the repo.'}
$null=[IO.Directory]::CreateDirectory($root)
$prefix=Join-Path $root ("hanoi-"+[DateTime]::UtcNow.ToString("yyyyMMdd-HHmmss")+'-'+[guid]::NewGuid().ToString('N'))
$plain="$prefix.sql"
$archive="$prefix.sql.dpapi"
Push-Location $edge
try{
    # CLI prints a short-lived signed URL on success, never echo it to terminal or CI.
    & $wr d1 export heritagequest-hanoi --remote --output $plain *> $null
    if($LASTEXITCODE -or !(Test-Path -LiteralPath $plain)){throw 'D1 export failed. Check account and D1 read permission.'}
    $bytes=[IO.File]::ReadAllBytes($plain)
    $encrypted=[Security.Cryptography.ProtectedData]::Protect($bytes,$null,'CurrentUser')
    [IO.File]::WriteAllBytes($archive,$encrypted)
    $roundtrip=Read-Archive $archive
    $sha=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($bytes))
    if($sha -cne [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($roundtrip))){throw 'Backup mismatch'}
    Test-Dump $roundtrip
    Write-Host "Verified archive $archive"
    Write-Host "SQL SHA256 $sha"
}finally{
    Pop-Location
    if(Test-Path -LiteralPath $plain){Remove-Item -LiteralPath $plain}
}
