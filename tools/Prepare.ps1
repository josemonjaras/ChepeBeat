$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$work = Join-Path $root 'build_project'
function Run-Flutter { param([string[]]$Arguments) & flutter @Arguments; if ($LASTEXITCODE -ne 0) { throw "Flutter falló: $($Arguments -join ' ')" } }
if (-not (Get-Command flutter -ErrorAction SilentlyContinue)) { throw 'Instala Flutter estable y agrega flutter\bin al PATH. Consulta LEEME.md.' }
if (-not (Test-Path (Join-Path $work 'android\app\src\main\AndroidManifest.xml')) -or -not (Test-Path (Join-Path $work 'windows\CMakeLists.txt'))) {
  Run-Flutter -Arguments @('create','--platforms=android,windows','--org','sv.chepebeat','--project-name','chepebeat',$work)
}
Copy-Item (Join-Path $root 'pubspec.yaml') (Join-Path $work 'pubspec.yaml') -Force
Copy-Item (Join-Path $root 'lib\*') (Join-Path $work 'lib') -Force
$test = Join-Path $work 'test'; New-Item $test -ItemType Directory -Force | Out-Null
$default = Join-Path $test 'widget_test.dart'; if (Test-Path $default) { Remove-Item $default }
Copy-Item (Join-Path $root 'test\*') $test -Force
$main = Join-Path $work 'android\app\src\main'
$kotlin = Join-Path $main 'kotlin\sv\chepebeat\chepebeat'; New-Item $kotlin -ItemType Directory -Force | Out-Null
Copy-Item (Join-Path $root 'platform\android\MainActivity.kt') $kotlin -Force
$manifest = Join-Path $main 'AndroidManifest.xml'
Copy-Item (Join-Path $root 'platform\android\AndroidManifest.xml') $manifest -Force
# Flutter's generated app build uses the SDK defaults; set the minimum Android API to 23.
$gradle = Join-Path $work 'android\app\build.gradle.kts'
if (Test-Path $gradle) { $g = Get-Content $gradle -Raw; $g = $g -replace 'minSdk\s*=\s*flutter\.minSdkVersion','minSdk = 23'; [IO.File]::WriteAllText($gradle,$g,(New-Object Text.UTF8Encoding($false))) }
else { $gradle=Join-Path $work 'android\app\build.gradle'; if(Test-Path $gradle){$g=Get-Content $gradle -Raw; $g=$g -replace 'minSdkVersion\s+flutter\.minSdkVersion','minSdkVersion 23'; [IO.File]::WriteAllText($gradle,$g,(New-Object Text.UTF8Encoding($false)))} }
# Copy original icon into generated platform resources.
foreach($density in @('mdpi','hdpi','xhdpi','xxhdpi','xxxhdpi')){Copy-Item (Join-Path $root "platform\android\icons\$density.png") (Join-Path $main "res\mipmap-$density\ic_launcher.png") -Force}
Copy-Item (Join-Path $root 'platform\app_icon.ico') (Join-Path $work 'windows\runner\resources\app_icon.ico') -Force
$rc=Join-Path $work 'windows\runner\Runner.rc'; if(Test-Path $rc){$g=Get-Content $rc -Raw; $g=$g -replace '"chepebeat"','"ChepeBeat"'; [IO.File]::WriteAllText($rc,$g,(New-Object Text.UTF8Encoding($false)))}
Push-Location $work
try { Run-Flutter -Arguments @('pub','get'); Run-Flutter -Arguments @('analyze','--no-fatal-infos','--no-fatal-warnings'); Run-Flutter -Arguments @('test') } finally { Pop-Location }
