param([switch]$SkipTests)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$javaExe = if(Test-Path 'C:\Program Files\Java\jdk-21\bin\java.exe'){'C:\Program Files\Java\jdk-21\bin\java.exe'} elseif($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")){"$env:JAVA_HOME\bin\java.exe"} else {(Get-Command java -ErrorAction Stop).Source}
$mavenRoot=Join-Path $PSScriptRoot '.tools\apache-maven-3.9.9'
if(!(Test-Path "$mavenRoot\bin\m2.conf")){
 New-Item -ItemType Directory -Force (Join-Path $PSScriptRoot '.tools') | Out-Null
 $zip=Join-Path $PSScriptRoot '.tools\maven.zip'
 Invoke-WebRequest 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip' -OutFile $zip
 # Pinned SHA-512 published by Apache for apache-maven-3.9.9-bin.zip: never unpack and run a tampered or truncated download.
 $expected='8beac8d11ef208f1e2a8df0682b9448a9a363d2ad13ca74af43705549e72e74c9378823bf689287801cbbfc2f6ea9596201d19ccacfdfb682ee8a2ff4c4418ba'
 if((Get-FileHash -LiteralPath $zip -Algorithm SHA512).Hash -ne $expected){Remove-Item -LiteralPath $zip -Force;throw 'Maven download failed its SHA-512 check. Run build.ps1 again.'}
 Expand-Archive -LiteralPath $zip -DestinationPath (Join-Path $PSScriptRoot '.tools') -Force
}
$mavenArgs=@("-Dmaven.multiModuleProjectDirectory=$PSScriptRoot","-Dmaven.home=$mavenRoot",'-classpath',"$mavenRoot\boot\plexus-classworlds-2.8.0.jar","-Dclassworlds.conf=$mavenRoot\bin\m2.conf",'org.codehaus.plexus.classworlds.launcher.Launcher',"-Dmaven.repo.local=$PSScriptRoot\.tools\repository",'-B','package')
if($SkipTests){$mavenArgs+='-DskipTests'}
& $javaExe @mavenArgs
if($LASTEXITCODE -ne 0){throw 'Build failed. See output above.'}
