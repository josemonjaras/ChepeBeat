param([ValidateSet('android','windows','both')][string]$Target='both')
$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot 'Prepare.ps1')
$work=Join-Path $root 'build_project'; $out=Join-Path $root 'SALIDA'; New-Item $out -ItemType Directory -Force | Out-Null
Push-Location $work
try {
 if($Target -in @('android','both')){
   & flutter build apk --release
   if($LASTEXITCODE -ne 0){throw 'Falló la compilación Android.'}
   Copy-Item 'build\app\outputs\flutter-apk\app-release.apk' (Join-Path $out 'ChepeBeat-Android-pruebas.apk') -Force
 }
 if($Target -in @('windows','both')){
   & flutter build windows --release
   if($LASTEXITCODE -ne 0){throw 'Falló la compilación Windows.'}
   $release=Join-Path $work 'build\windows\x64\runner\Release'
   if(-not(Test-Path $release)){$release=Join-Path $work 'build\windows\runner\Release'}
   $dest=Join-Path $out 'ChepeBeat-Windows'; New-Item $dest -ItemType Directory -Force|Out-Null
   Copy-Item (Join-Path $release '*') $dest -Recurse -Force
   $iscc=Get-Command ISCC.exe -ErrorAction SilentlyContinue
   if(-not $iscc){$candidate=Join-Path ${env:ProgramFiles(x86)} 'Inno Setup 6\ISCC.exe';if(Test-Path $candidate){$iscc=Get-Item $candidate}}
   if($iscc){& $iscc.FullName (Join-Path $root 'installer\ChepeBeat.iss');if($LASTEXITCODE -ne 0){throw 'Falló Inno Setup.'}}else{Write-Host 'Inno Setup no detectado. La carpeta portable está disponible.' -ForegroundColor Yellow}
 }
 Write-Host "Resultado: $out" -ForegroundColor Green
} finally {Pop-Location}
