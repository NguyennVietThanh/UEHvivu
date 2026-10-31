param([switch]$SkipTests)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$javaExe = if(Test-Path 'C:\Program Files\Java\jdk-21\bin\java.exe'){'C:\Program Files\Java\jdk-21\bin\java.exe'} elseif($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")){"$env:JAVA_HOME\bin\java.exe"} else {(Get-Command java -ErrorAction Stop).Source}
$mavenRoot=Join-Path $PSScriptRoot '.tools\apache-maven-3.9.9'
if(!(Test-Path "$mavenRoot\bin\m2.conf")){
 New-Item -ItemType Directory -Force (Join-Path $PSScriptRoot '.tools') | Out-Null
 $zip=Join-Path $PSScriptRoot '.tools\maven.zip'
 Invoke-WebRequest 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip' -OutFile $zip
 Expand-Archive -LiteralPath $zip -DestinationPath (Join-Path $PSScriptRoot '.tools') -Force
}
$mavenArgs=@("-Dmaven.multiModuleProjectDirectory=$PSScriptRoot","-Dmaven.home=$mavenRoot",'-classpath',"$mavenRoot\boot\plexus-classworlds-2.8.0.jar","-Dclassworlds.conf=$mavenRoot\bin\m2.conf",'org.codehaus.plexus.classworlds.launcher.Launcher',"-Dmaven.repo.local=$PSScriptRoot\.tools\repository",'-B','package')
if($SkipTests){$mavenArgs+='-DskipTests'}
& $javaExe @mavenArgs
if($LASTEXITCODE -ne 0){throw 'Build failed. See output above.'}
