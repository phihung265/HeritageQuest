#Requires -Version 7.0
# Local operator only. Never grant a role based solely on an unverified email address.
param(
    [Parameter(Mandatory)][ValidatePattern('^(user|guest)-[a-f0-9-]{36}$')][string]$UserId,
    [Parameter(Mandatory)][ValidateSet('TOURIST','ORGANIZER','ADMIN')][string]$Role,
    [ValidatePattern('^(heritagequest-web|heritagequest-prod|heritagequest|hq-[a-z0-9-]+-test)$')][string]$Project='heritagequest-web'
)
$ErrorActionPreference='Stop'
$roleName=$Role.ToUpperInvariant()
$statement=@"
SET NOCOUNT ON;
SET XACT_ABORT ON;
SET QUOTED_IDENTIFIER ON;
SET ARITHABORT ON;
BEGIN TRAN;
UPDATE dbo.Accounts SET role='$roleName' WHERE userId='$UserId' AND email IS NOT NULL;
IF @@ROWCOUNT<>1 THROW 51000, 'Expected a registered account', 1;
DELETE FROM dbo.Sessions WHERE userId='$UserId';
COMMIT;
"@
$statement | docker compose -p $Project -f "$PSScriptRoot/../compose.yaml" exec -T sqlserver bash -c 'SQLCMDPASSWORD="$MSSQL_SA_PASSWORD" /opt/mssql-tools18/bin/sqlcmd -S localhost -U sa -C -b -d HQ_Auth'
if ($LASTEXITCODE) {throw 'Could not update role'}
Write-Host "Role updated to $roleName. Sign in again."
