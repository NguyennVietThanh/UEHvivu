param([string]$Destination='D:\App\UEHvivu-backups',[string]$Server='localhost',[int]$Port=1433,[switch]$SkipTestRestore)
# Sao luu ma nguon, file jar dang dung va database UEHvivu vao mot thu muc theo ngay gio.
# Database dung Windows Authentication: tai khoan Windows dang chay script can quyen sysadmin; khong hoi mat khau.
# Mac dinh con khoi phuc thu ban backup vao mot database tam, so sanh so dong roi xoa ban tam.
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
$stamp=Get-Date -Format 'yyyy-MM-dd_HHmmss'
$target=Join-Path $Destination $stamp
New-Item -ItemType Directory -Force $target | Out-Null
Write-Host "Sao luu vao $target"

# 1. Ma nguon: bo qua build (target), cong cu tai ve (.tools), du lieu demo H2 (.data), cau hinh IDE va log.
Add-Type -AssemblyName System.IO.Compression,System.IO.Compression.FileSystem
$files=Get-ChildItem $root -Force | Where-Object { $_.Name -notin 'target','.tools','.data','.idea','.git' } |
 ForEach-Object { if($_.PSIsContainer){Get-ChildItem $_.FullName -Recurse -File -Force}else{$_} } | Where-Object { $_.Extension -ne '.log' }
$zip=[System.IO.Compression.ZipFile]::Open((Join-Path $target 'ma-nguon.zip'),'Create')
try{foreach($f in $files){[void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,$f.FullName,$f.FullName.Substring($root.Length+1).Replace('\','/'),'Optimal')}}finally{$zip.Dispose()}
Write-Host "  Ma nguon: $($files.Count) file -> ma-nguon.zip"

# 2. File jar dang dung: chay lai ngay duoc dung ban nay ma khong can build.
$jar=Join-Path $root 'target\uehvivu-1.0.0.jar'
if(Test-Path $jar){Copy-Item $jar (Join-Path $target 'uehvivu-1.0.0.jar');Write-Host "  File jar: build luc $((Get-Item $jar).LastWriteTime.ToString('yyyy-MM-dd HH:mm'))"}else{Write-Host '  Chua co file jar (chua build) - bo qua.'}

# 3. Database. SQL Server tu ghi file .bak bang tai khoan dich vu, nen cap quyen ghi tren thu muc nay.
Add-Type -AssemblyName System.Data
$cn=New-Object System.Data.SqlClient.SqlConnection("Data Source=$Server,$Port;Initial Catalog=master;Integrated Security=SSPI;Encrypt=True;TrustServerCertificate=True;Connect Timeout=15")
$cn.Open()
function Sql($text,$params=@{}){$c=$cn.CreateCommand();$c.CommandTimeout=600;$c.CommandText=$text;foreach($k in $params.Keys){[void]$c.Parameters.AddWithValue($k,$params[$k])};$c.ExecuteScalar()}
function Counts($db){Sql "SELECT CONCAT('don=',(SELECT COUNT(*) FROM [$db].dbo.bookings),' tai_khoan=',(SELECT COUNT(*) FROM [$db].dbo.accounts),' dich_vu=',(SELECT COUNT(*) FROM [$db].dbo.offers),' ton_cho=',(SELECT COUNT(*) FROM [$db].dbo.stocks),' migration=V',(SELECT MAX(CAST(version AS int)) FROM [$db].dbo.flyway_schema_history))"}
try{
 $service=Sql "SELECT service_account FROM sys.dm_server_services WHERE servicename LIKE N'SQL Server (%'"
 & icacls $target /grant "${service}:(OI)(CI)M" | Out-Null
 $bak=Join-Path $target 'UEHvivu.bak'
 Sql "BACKUP DATABASE [UEHvivu] TO DISK=@f WITH COPY_ONLY, CHECKSUM, INIT, COMPRESSION, NAME=@n" @{'@f'=$bak;'@n'="UEHvivu $stamp"} | Out-Null
 Sql "RESTORE VERIFYONLY FROM DISK=@f WITH CHECKSUM" @{'@f'=$bak} | Out-Null
 $live=Counts 'UEHvivu'
 Write-Host "  Database: UEHvivu.bak ($([math]::Round((Get-Item $bak).Length/1MB,1)) MB), kiem tra checksum: dat"
 Write-Host "  Du lieu luc sao luu: $live"

 # 4. Khoi phuc thu vao database tam: chung minh file backup dung duoc that.
 $check='UEHvivu_kiem_tra_backup';$restored='(bo qua)'
 if(!$SkipTestRestore){
  $dataPath=Sql "SELECT CAST(SERVERPROPERTY('InstanceDefaultDataPath') AS nvarchar(400))"
  $c=$cn.CreateCommand();$c.CommandText="RESTORE FILELISTONLY FROM DISK=@f";[void]$c.Parameters.AddWithValue('@f',$bak);$t=New-Object System.Data.DataTable;$t.Load($c.ExecuteReader())
  $moves=($t.Rows|ForEach-Object{$ext=if($_.Type -eq 'L'){'_log.ldf'}else{'.mdf'};"MOVE N'$($_.LogicalName)' TO N'$dataPath$check$ext'"}) -join ', '
  Sql "IF DB_ID(N'$check') IS NOT NULL BEGIN ALTER DATABASE [$check] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [$check]; END" | Out-Null
  try{
   Sql "RESTORE DATABASE [$check] FROM DISK=@f WITH $moves, CHECKSUM, RECOVERY" @{'@f'=$bak} | Out-Null
   $restored=Counts $check
  }finally{Sql "IF DB_ID(N'$check') IS NOT NULL BEGIN ALTER DATABASE [$check] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [$check]; END" | Out-Null}
  if($restored -ne $live){throw "Ban khoi phuc thu khong khop du lieu goc: $restored / $live"}
  Write-Host "  Khoi phuc thu: dat (du lieu khop, da xoa database tam)"
 }
}finally{$cn.Dispose()}

# 5. Huong dan khoi phuc va ma bam de kiem tra file con nguyen ven.
$hashes=Get-ChildItem $target -File | ForEach-Object { '  {0}  {1}' -f (Get-FileHash $_.FullName -Algorithm SHA256).Hash, $_.Name }
@"
BAN SAO LUU UEHvivu - $stamp
==================================================
Du lieu luc sao luu : $live
Khoi phuc thu       : $restored

NOI DUNG
  ma-nguon.zip       Ma nguon (src, docs, database, scripts, pom, cac script .ps1/.cmd, README).
  uehvivu-1.0.0.jar  File chay dang dung luc sao luu.
  UEHvivu.bak        Database UEHvivu tren SQL Server (COPY_ONLY, co checksum).

QUAY LAI DATABASE (ghi de du lieu hien tai; script tu sao luu ban hien tai truoc khi ghi de)
  1. Tat website: Ctrl+C trong cua so dang chay.
  2. PowerShell tai D:\App\UEHvivu:
       powershell -ExecutionPolicy Bypass -File .\restore-sqlserver.ps1 -BackupFile "$target\UEHvivu.bak"
  3. Chay lai website bang file jar cung ban sao luu (buoc duoi) hoac ban dang dung.

QUAY LAI FILE CHAY (khong can build)
  Chep uehvivu-1.0.0.jar trong thu muc nay de len D:\App\UEHvivu\target\uehvivu-1.0.0.jar
  roi chay run-sqlserver.cmd --trust-local-certificate --port 8082

QUAY LAI MA NGUON
  1. Doi ten thu muc D:\App\UEHvivu\src thanh src-loi (giu lai de doi chieu).
  2. Giai nen ma-nguon.zip de len D:\App\UEHvivu (giu nguyen .tools va target).
  3. Build lai: powershell -ExecutionPolicy Bypass -File .\build.ps1
  Luu y: database da len migration moi hon ban ma nguon cu thi phai quay lai ca database (buoc tren).

MA BAM SHA-256 (kiem tra file con nguyen ven bang Get-FileHash)
$($hashes -join "`r`n")
"@ | Out-File (Join-Path $target 'KHOI-PHUC.txt') -Encoding utf8
Write-Host "Xong. Huong dan: $target\KHOI-PHUC.txt"
