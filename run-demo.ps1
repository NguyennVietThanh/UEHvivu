$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if(!(Test-Path 'target\uehvivu-1.0.0.jar')){& "$PSScriptRoot\build.ps1"}
$javaExe=if(Test-Path 'C:\Program Files\Java\jdk-21\bin\java.exe'){'C:\Program Files\Java\jdk-21\bin\java.exe'}elseif($env:JAVA_HOME){"$env:JAVA_HOME\bin\java.exe"}else{(Get-Command java).Source}
Write-Host 'Demo only: H2 local file database, simulated payments, http://localhost:8080'
Write-Host 'Admin: admin@uehvivu.vn / DemoAdmin!2026 (first initialization only)'
& $javaExe -jar target\uehvivu-1.0.0.jar --spring.profiles.active=demo
