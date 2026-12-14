param([ValidateSet('android','windows','both')][string]$Target='both')
$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot 'Prepare.ps1')
$work=Join-Path $root 'build_project'; $out=Join-Path $root 'SALIDA'; New-Item $out -ItemType Directory -Force | Out-Null
Push-Location $work
try {
 if($Target -in @('android','both')){
   # Avoid Kotlin incremental-cache failures across Windows drive roots in CI.
   $gradleProps = Join-Path $work 'android\gradle.properties'
   $gradleText = Get-Content $gradleProps -Raw
   $gradleText = [regex]::Replace($gradleText, '(?m)^kotlin\.incremental\s*=.*\r?\n?', '')
   $gradleText = $gradleText.TrimEnd() + "`n" + 'kotlin.incremental=false' + "`n"
   [IO.File]::WriteAllText($gradleProps,$gradleText,[Text.UTF8Encoding]::new($false))
   # Align explicit legacy Android plugin compile SDKs with AndroidX API 36.
   # Do not change targetSdk or minSdk, or reduce any newer compile SDK.
   $plugins = Get-Content '.flutter-plugins-dependencies' -Raw | ConvertFrom-Json
   $sdkPattern = '(?m)^([ \t]*compileSdk(?:Version)?[ \t]*(?:=[ \t]*|\([ \t]*|[ \t]+))(\d+)(?=[ \t]*(?:\)|;|//|\r?$))'
   $patched = @()
   foreach ($plugin in $plugins.plugins.android) {
     foreach ($filename in @('build.gradle','build.gradle.kts')) {
       $gradlePath = Join-Path $plugin.path ('android\' + $filename)
       if (-not (Test-Path -LiteralPath $gradlePath -PathType Leaf)) { continue }
       $original = Get-Content -LiteralPath $gradlePath -Raw
       $updated = [regex]::Replace($original,$sdkPattern,[System.Text.RegularExpressions.MatchEvaluator]{
         param($match)
         if ([int]$match.Groups[2].Value -lt 36) { return $match.Groups[1].Value + '36' }
         return $match.Value
       })
       if ($updated -ne $original) {
         [IO.File]::WriteAllText($gradlePath,$updated,[Text.UTF8Encoding]::new($false))
         $patched += $plugin.name
         Write-Host ('compileSdk 36: ' + $plugin.name)
       }
     }
   }
   foreach ($required in @('audiotags','file_picker')) {
     if ($required -notin $patched) {
       $p = $plugins.plugins.android | Where-Object { $_.name -eq $required } | Select-Object -First 1
       if (-not $p) { throw ('No se encuentra el complemento ' + $required) }
       $paths = @('build.gradle','build.gradle.kts') | ForEach-Object { Join-Path $p.path ('android\' + $_) } | Where-Object { Test-Path -LiteralPath $_ -PathType Leaf }
       $matchesFound = @($paths | ForEach-Object { [regex]::Matches((Get-Content -LiteralPath $_ -Raw),$sdkPattern) } | Where-Object { [int]$_.Groups[2].Value -ge 36 })
       if ($matchesFound.Count -eq 0) { throw ('No se pudo verificar compileSdk >= 36 de ' + $required) }
     }
   }
   & flutter build apk --release
   if($LASTEXITCODE -ne 0){throw 'Falló la compilación Android.'}
   Copy-Item 'build\app\outputs\flutter-apk\app-release.apk' (Join-Path $out 'ChepeBeat-Android-pruebas.apk') -Force
 }
 if($Target -in @('windows','both')){
   # CMake 4.x cannot extract archives through Flutter plugin symlinks.
   $plugins = Get-Content '.flutter-plugins-dependencies' -Raw | ConvertFrom-Json
   $audioPlugin = $plugins.plugins.windows | Where-Object { $_.name -eq 'audiotags' } | Select-Object -First 1
   if (-not $audioPlugin) { throw 'No se encuentra la dependencia nativa audiotags.' }
   $audioCmake = Join-Path $audioPlugin.path 'windows\CMakeLists.txt'
   $cmakeText = Get-Content $audioCmake -Raw
   if ($cmakeText -notmatch 'CHEPEBEAT_REAL_SOURCE_DIR') {
     $old = 'WORKING_DIRECTORY ${CMAKE_CURRENT_SOURCE_DIR}'
     if (-not $cmakeText.Contains($old)) { throw 'Cambió el CMake de audiotags; revisar la corrección.' }
     $cmakeText = $cmakeText.Replace('execute_process(', 'get_filename_component(CHEPEBEAT_REAL_SOURCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}" REALPATH)' + [Environment]::NewLine + '  execute_process(')
     $cmakeText = $cmakeText.Replace($old, 'WORKING_DIRECTORY "${CHEPEBEAT_REAL_SOURCE_DIR}"')
     [IO.File]::WriteAllText($audioCmake,$cmakeText,[Text.UTF8Encoding]::new($false))
   }
   & flutter build windows --release
   if($LASTEXITCODE -ne 0){throw 'Falló la compilación Windows.'}
   $release=Join-Path $work 'build\windows\x64\runner\Release'
   if(-not(Test-Path $release)){$release=Join-Path $work 'build\windows\runner\Release'}
   $dest=Join-Path $out 'ChepeBeat-Windows'; New-Item $dest -ItemType Directory -Force|Out-Null
   Copy-Item (Join-Path $release '*') $dest -Recurse -Force
   $iscc = Join-Path ${env:ProgramFiles(x86)} 'Inno Setup 6\ISCC.exe'
   if (-not (Test-Path -LiteralPath $iscc -PathType Leaf)) {
     $command = Get-Command ISCC.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
     if (-not $command) { throw 'Inno Setup no detectado; no se puede generar el instalador.' }
     $iscc = $command.Path
   }
   & $iscc (Join-Path $root 'installer\ChepeBeat.iss')
   if ($LASTEXITCODE -ne 0) { throw 'Falló Inno Setup.' }
   if (-not (Test-Path (Join-Path $out 'ChepeBeat-Windows-Setup.exe') -PathType Leaf)) { throw 'No se generó el instalador EXE.' }
 }
 Write-Host "Resultado: $out" -ForegroundColor Green
} finally {Pop-Location}
