#Requires -Version 7.0
# Offline set of application databases. Requires an idle Compose project.
param(
  [Parameter(Mandatory)][ValidateSet('Backup','Restore')][string]$Action,
  [Parameter(Mandatory)][ValidatePattern('^[a-z0-9][a-z0-9_-]+$')][string]$Project,
  [Parameter(Mandatory)][string]$Directory
)
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath($Directory)
$repo=[IO.Path]::GetFullPath("$PSScriptRoot/../")
if($root.StartsWith($repo,[StringComparison]::OrdinalIgnoreCase)){throw 'Store backups outside the repository'}
$containers=@(docker ps --filter "label=com.docker.compose.project=$Project" --format '{{.ID}} {{.Label "com.docker.compose.service"}}')
if($LASTEXITCODE -or $containers.Count -ne 1 -or $containers[0] -notmatch '^([a-f0-9]+) sqlserver$'){
  throw 'Stop all services except sqlserver first. Check project name.'
}
$server=$Matches[1]
function Invoke-DatabaseQuery([string]$Query) {
  $result="SET NOCOUNT ON;`n$Query"|docker exec -i $server bash -c 'SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -S localhost -U sa -C -b -W -h -1 -t 600'
  if($LASTEXITCODE){throw "SQL failed. $result"}
  $result
}
$dbs=@('HQ_Auth','HQ_POIContent','HQ_TourQuest','HQ_CheckIn','heritage_progress','HQ_Reward')
$current=@(Invoke-DatabaseQuery "SELECT name FROM sys.databases WHERE database_id>4")
if($Action -eq 'Backup'){
  if($dbs.Where({$_ -notin $current})){throw 'Missing required database'}
  if('HQ_Progress' -in $current){$dbs+='HQ_Progress'}
  New-Item -ItemType Directory -Path $root -ErrorAction Stop|Out-Null
}else{
  if($current.Count){throw 'Restore only to a fresh SQL instance'}
  if(Test-Path -LiteralPath "$root/HQ_Progress.bak"){$dbs+='HQ_Progress'}
  foreach($db in $dbs){
    $file="$root/$db.bak"
    if((Get-FileHash -LiteralPath $file).Hash -cne (Get-Content -LiteralPath "$file.sha256" -Raw).Trim()){throw "Checksum mismatch $db"}
  }
}
foreach($db in $dbs){
  $file="$root/$db.bak"
  $temp="/tmp/hq-$([guid]::NewGuid().ToString('N')).bak"
  $verify="RESTORE VERIFYONLY FROM DISK=N'$temp' WITH CHECKSUM;"
  try{
    if($Action -eq 'Backup'){
      Invoke-DatabaseQuery "BACKUP DATABASE [$db] TO DISK=N'$temp' WITH COPY_ONLY,CHECKSUM; $verify"|Out-Null
      docker cp "${server}:$temp" $file
      if($LASTEXITCODE){throw "Copy failed $db"}
      (Get-FileHash -LiteralPath $file).Hash|Set-Content -LiteralPath "$file.sha256" -Encoding ascii
    }else{
      docker cp $file "${server}:$temp"
      if($LASTEXITCODE){throw "Copy failed $db"}
      Invoke-DatabaseQuery "$verify RESTORE DATABASE [$db] FROM DISK=N'$temp' WITH CHECKSUM,RECOVERY; DBCC CHECKDB ([$db]) WITH NO_INFOMSGS;"|Out-Null
    }
    Write-Host "PASS $Action $db"
  }finally{
    docker exec --user root $server rm -f -- $temp
    if($LASTEXITCODE){throw "Remove temporary file $temp on $server"}
  }
}
