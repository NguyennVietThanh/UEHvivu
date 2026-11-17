param([string]$Server='THANH',[int]$Port=1433,[string]$User='sa',[switch]$TrustLocalCertificate,[switch]$Seed,[switch]$SimulatePayments)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if(!(Test-Path 'target\uehvivu-1.0.0.jar')){& "$PSScriptRoot\build.ps1"}
$securePassword=Read-Host "SQL Server password for $User (not stored)" -AsSecureString
$bstr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
$original=@{};foreach($name in @('DB_URL','DB_USER','DB_PASSWORD','APP_SEED','ADMIN_PASSWORD','DEMO_PAYMENTS')){$original[$name]=[Environment]::GetEnvironmentVariable($name,'Process')}
try{
 $env:DB_PASSWORD=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
 $env:DB_USER=$User
 $trust=if($TrustLocalCertificate){'true'}else{'false'}
 $env:DB_URL="jdbc:sqlserver://${Server}:$Port;databaseName=UEHvivu;encrypt=true;trustServerCertificate=$trust"
 Add-Type -AssemblyName System.Data
 $builder=New-Object System.Data.SqlClient.SqlConnectionStringBuilder
 $builder['Data Source']="$Server,$Port";$builder['Initial Catalog']='master';$builder['User ID']=$User;$builder['Password']=$env:DB_PASSWORD;$builder['Encrypt']=$true;$builder['TrustServerCertificate']=[bool]$TrustLocalCertificate;$builder['Connect Timeout']=10
 $connection=New-Object System.Data.SqlClient.SqlConnection($builder.ConnectionString)
 try{$connection.Open();$command=$connection.CreateCommand();$command.CommandText="IF DB_ID(N'UEHvivu') IS NULL CREATE DATABASE [UEHvivu]";[void]$command.ExecuteNonQuery()}finally{$connection.Dispose()}
 $env:APP_SEED=if($Seed){'true'}else{'false'}
 $env:DEMO_PAYMENTS=if($SimulatePayments){'true'}else{'false'}
 if($Seed){$secureAdmin=Read-Host 'Initial admin password (at least 12 characters)' -AsSecureString;$adminBstr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureAdmin);try{$env:ADMIN_PASSWORD=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($adminBstr);if($env:ADMIN_PASSWORD.Length -lt 12){throw 'Admin password needs at least 12 characters.'}}finally{[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($adminBstr)}}
 # Optional settings (mail, Turnstile, public URL) from .env beside this script: one KEY=VALUE per line, # starts a comment. .env is never committed.
 # DB_* lines are for IntelliJ only: this script asks for the database password itself and keeps its own values.
 if(Test-Path "$PSScriptRoot\.env"){foreach($line in Get-Content "$PSScriptRoot\.env" -Encoding UTF8){if($line -match '^\s*([A-Z][A-Z0-9_]*)\s*=\s*(.*?)\s*$' -and $Matches[1] -notlike 'DB_*'){[Environment]::SetEnvironmentVariable($Matches[1],$Matches[2],'Process')}};Write-Host 'Loaded settings from .env'}
 $javaExe=if(Test-Path 'C:\Program Files\Java\jdk-21\bin\java.exe'){'C:\Program Files\Java\jdk-21\bin\java.exe'}elseif($env:JAVA_HOME){"$env:JAVA_HOME\bin\java.exe"}else{(Get-Command java).Source}
 Write-Host 'Starting UEHvivu with SQL Server. Open http://localhost:8080'
 & $javaExe -jar target\uehvivu-1.0.0.jar --spring.profiles.active=sqlserver
}finally{
 [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
 foreach($name in $original.Keys){[Environment]::SetEnvironmentVariable($name,$original[$name],'Process')}
}
