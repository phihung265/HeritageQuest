#Requires -Version 7.0
# Run as the Windows user who owns this Wrangler login.
[CmdletBinding(DefaultParameterSetName='Capture')]
param(
  [Parameter(Mandatory,ParameterSetName='Capture')][string]$Directory,
  [Parameter(Mandatory,ParameterSetName='Verify')][string]$VerifyFile
)
$ErrorActionPreference='Stop'
if(!$IsWindows){throw 'The encrypted backup requires Windows DPAPI.'}
$repo=[IO.Path]::GetFullPath("$PSScriptRoot/../")
function Get-Snapshot {
    $start=[Diagnostics.ProcessStartInfo]::new('node')
    $start.UseShellExecute=$false
    $start.RedirectStandardOutput=$true
    $start.ArgumentList.Add((Join-Path $PSScriptRoot 'snapshot-d1.cjs'))
    $start.ArgumentList.Add('--pipe')
    $buffer=[IO.MemoryStream]::new()
    $proc=[Diagnostics.Process]::Start($start)
    try {
        $proc.StandardOutput.BaseStream.CopyTo($buffer)
        $proc.WaitForExit()
        if($proc.ExitCode -or !$buffer.Length){throw 'No verified snapshot. Existing backups were not changed.'}
        return ,$buffer.ToArray()
    } finally {$proc.Dispose();$buffer.Dispose()}
}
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
$archive="$prefix.sql.dpapi"
$partial="$archive.partial"
$bytes=Get-Snapshot
Test-Dump $bytes
try{
    $encrypted=[Security.Cryptography.ProtectedData]::Protect($bytes,$null,'CurrentUser')
    [IO.File]::WriteAllBytes($partial,$encrypted)
    $roundtrip=Read-Archive $partial
    $sha=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($bytes))
    if($sha -cne [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($roundtrip))){throw 'Backup mismatch'}
    Test-Dump $roundtrip
    [IO.File]::Move($partial,$archive)
    Write-Host "Verified archive $archive"
    Write-Host "SQL SHA256 $sha"
}finally{
    if(Test-Path -LiteralPath $partial){Remove-Item -LiteralPath $partial}
}
