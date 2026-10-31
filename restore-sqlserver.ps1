param([Parameter(Mandatory=$true)][string]$BackupFile,[string]$Database='UEHvivu',[string]$Server='localhost',[int]$Port=1433,[string]$SafetyFolder='D:\App\UEHvivu-backups\truoc-khoi-phuc',[switch]$Force)
# Khoi phuc database tu file .bak do backup.ps1 tao. GHI DE du lieu hien tai cua database dich.
# Truoc khi ghi de, script tu sao luu ban hien tai vao $SafetyFolder de con quay lai duoc.
# Tat website truoc khi chay. Windows Authentication (quyen sysadmin), khong hoi mat khau.
$ErrorActionPreference='Stop'
$BackupFile=(Resolve-Path $BackupFile).Path
Write-Host "Khoi phuc database [$Database] tren $Server tu:"
Write-Host "  $BackupFile"
Write-Host "Du lieu hien tai cua [$Database] se bi GHI DE (ban hien tai duoc sao luu truoc vao $SafetyFolder)."
if(!$Force){$answer=Read-Host 'Go KHOI PHUC de tiep tuc, Enter de huy';if($answer -ne 'KHOI PHUC'){Write-Host 'Da huy, khong thay doi gi.';return}}

Add-Type -AssemblyName System.Data
$cn=New-Object System.Data.SqlClient.SqlConnection("Data Source=$Server,$Port;Initial Catalog=master;Integrated Security=SSPI;Encrypt=True;TrustServerCertificate=True;Connect Timeout=15")
$cn.Open()
function Sql($text,$params=@{}){$c=$cn.CreateCommand();$c.CommandTimeout=600;$c.CommandText=$text;foreach($k in $params.Keys){[void]$c.Parameters.AddWithValue($k,$params[$k])};$c.ExecuteScalar()}
try{
 $service=Sql "SELECT service_account FROM sys.dm_server_services WHERE servicename LIKE N'SQL Server (%'"
 Sql "RESTORE VERIFYONLY FROM DISK=@f WITH CHECKSUM" @{'@f'=$BackupFile} | Out-Null
 Write-Host 'File backup: kiem tra checksum dat.'
 $exists=[bool](Sql "SELECT CASE WHEN DB_ID(@d) IS NULL THEN 0 ELSE 1 END" @{'@d'=$Database})

 # 1. Sao luu ban hien tai truoc khi ghi de.
 if($exists){
  New-Item -ItemType Directory -Force $SafetyFolder | Out-Null
  & icacls $SafetyFolder /grant "${service}:(OI)(CI)M" | Out-Null
  $safety=Join-Path $SafetyFolder ("$Database-"+(Get-Date -Format 'yyyy-MM-dd_HHmmss')+'.bak')
  Sql "BACKUP DATABASE [$Database] TO DISK=@f WITH COPY_ONLY, CHECKSUM, INIT, COMPRESSION" @{'@f'=$safety} | Out-Null
  Write-Host "Da sao luu ban hien tai: $safety"
 }

 # 2. Giu nguyen vi tri file cua database dich (hoac thu muc mac dinh neu chua co database).
 $c=$cn.CreateCommand();$c.CommandText="RESTORE FILELISTONLY FROM DISK=@f";[void]$c.Parameters.AddWithValue('@f',$BackupFile);$files=New-Object System.Data.DataTable;$files.Load($c.ExecuteReader())
 $dataPath=Sql "SELECT CAST(SERVERPROPERTY('InstanceDefaultDataPath') AS nvarchar(400))"
 $moves=foreach($f in $files.Rows){
  $type=if($f.Type -eq 'L'){'LOG'}else{'ROWS'}
  $current=if($exists){Sql "SELECT TOP 1 physical_name FROM sys.master_files WHERE database_id=DB_ID(@d) AND type_desc=@t ORDER BY file_id" @{'@d'=$Database;'@t'=$type}}
  $path=if($current){$current}else{$dataPath+$Database+$(if($type -eq 'LOG'){'_log.ldf'}else{'.mdf'})}
  "MOVE N'$($f.LogicalName)' TO N'$path'"
 }

 # 3. Ngat ket noi dang mo, khoi phuc, mo lai cho moi nguoi dung.
 if($exists){Sql "ALTER DATABASE [$Database] SET SINGLE_USER WITH ROLLBACK IMMEDIATE" | Out-Null}
 try{Sql "RESTORE DATABASE [$Database] FROM DISK=@f WITH REPLACE, $($moves -join ', '), CHECKSUM, RECOVERY" @{'@f'=$BackupFile} | Out-Null}
 finally{Sql "IF DB_ID(@d) IS NOT NULL ALTER DATABASE [$Database] SET MULTI_USER" @{'@d'=$Database} | Out-Null}
 $summary=Sql "SELECT CONCAT('don=',(SELECT COUNT(*) FROM [$Database].dbo.bookings),' tai_khoan=',(SELECT COUNT(*) FROM [$Database].dbo.accounts),' dich_vu=',(SELECT COUNT(*) FROM [$Database].dbo.offers),' migration=V',(SELECT MAX(CAST(version AS int)) FROM [$Database].dbo.flyway_schema_history))"
 Write-Host "Da khoi phuc [$Database]: $summary"
 Write-Host 'Chay lai website bang file jar cung ban (xem KHOI-PHUC.txt trong thu muc backup).'
}finally{$cn.Dispose()}
