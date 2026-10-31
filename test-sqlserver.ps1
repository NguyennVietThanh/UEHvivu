param([string]$Server='localhost',[int]$Port=1433)
# Runs the SQL Server integration tests with Windows Authentication against UEHvivu_test.
# The live database UEHvivu is never touched; no password is needed or stored.
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$javaExe = if(Test-Path 'C:\Program Files\Java\jdk-21\bin\java.exe'){'C:\Program Files\Java\jdk-21\bin\java.exe'} elseif($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")){"$env:JAVA_HOME\bin\java.exe"} else {(Get-Command java -ErrorAction Stop).Source}
$mavenRoot=Join-Path $PSScriptRoot '.tools\apache-maven-3.9.9'
if(!(Test-Path "$mavenRoot\bin\m2.conf")){throw 'Maven chua co. Chay .\build.ps1 mot lan truoc.'}

# Windows Authentication for the JDBC driver needs Microsoft's native DLL matching mssql-jdbc 12.10.2.
$native=Join-Path $PSScriptRoot '.tools\native'
$dll=Join-Path $native 'mssql-jdbc_auth-12.10.2.x64.dll'
$dllSha256='8B3EB5197BA1341A2FF5029F8707FA562B0515BC806B939B8A02608861977A1D'
if(!(Test-Path $dll)){
 New-Item -ItemType Directory -Force $native | Out-Null
 Invoke-WebRequest 'https://repo1.maven.org/maven2/com/microsoft/sqlserver/mssql-jdbc_auth/12.10.2.x64/mssql-jdbc_auth-12.10.2.x64.dll' -OutFile $dll -UseBasicParsing
}
$signature=Get-AuthenticodeSignature $dll
if((Get-FileHash $dll -Algorithm SHA256).Hash -ne $dllSha256 -or $signature.Status -ne 'Valid' -or $signature.SignerCertificate.Subject -notmatch 'O=Microsoft Corporation'){
 Remove-Item $dll -Force
 throw 'File mssql-jdbc_auth khong dung ma bam hoac chu ky Microsoft. Da xoa, hay chay lai.'
}

Add-Type -AssemblyName System.Data
$connection=New-Object System.Data.SqlClient.SqlConnection("Data Source=$Server,$Port;Initial Catalog=master;Integrated Security=SSPI;Encrypt=True;TrustServerCertificate=True;Connect Timeout=10")
try{$connection.Open();$command=$connection.CreateCommand();$command.CommandText="IF DB_ID(N'UEHvivu_test') IS NULL CREATE DATABASE [UEHvivu_test]";[void]$command.ExecuteNonQuery()}finally{$connection.Dispose()}

$previous=$env:IT_SQLSERVER
try{
 $env:IT_SQLSERVER="${Server}:$Port"
 $mavenArgs=@("-Dmaven.multiModuleProjectDirectory=$PSScriptRoot","-Dmaven.home=$mavenRoot",'-classpath',"$mavenRoot\boot\plexus-classworlds-2.8.0.jar","-Dclassworlds.conf=$mavenRoot\bin\m2.conf",'org.codehaus.plexus.classworlds.launcher.Launcher',"-Dmaven.repo.local=$PSScriptRoot\.tools\repository",'-B','test','-Dgroups=sqlserver','-Duehvivu.excludedTestGroups=none',"-DargLine=-Djava.library.path=$native")
 & $javaExe @mavenArgs
 if($LASTEXITCODE -ne 0){throw 'SQL Server tests failed. See output above.'}
}finally{$env:IT_SQLSERVER=$previous}
