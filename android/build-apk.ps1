# Construye el APK sin Gradle, usando solo las herramientas del SDK de Android.
#
# Por que sin Gradle: el JDK que trae Android Studio en esta maquina es el 25, y
# ni Gradle 8.6 ni AGP 8.4 (los que estan en cache) lo soportan todavia. aapt2,
# javac, d8, zipalign y apksigner si funcionan, y no necesitan descargar nada.
#
# Uso:  powershell -ExecutionPolicy Bypass -File build-apk.ps1

$ErrorActionPreference = "Stop"

$here     = Split-Path -Parent $MyInvocation.MyCommand.Path
$sdk      = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$buildTls = Join-Path $sdk "build-tools\34.0.0"
$platform = Join-Path $sdk "platforms\android-34\android.jar"
$jdk      = "C:\Program Files\Android\Android Studio\jbr\bin"

$aapt2    = Join-Path $buildTls "aapt2.exe"
# d8.bat y apksigner.bat lanzan el java del PATH, que aqui es un JRE 8 viejo y no
# puede cargar estas herramientas. Invocamos los .jar con el JDK de Android Studio.
$d8Jar    = Join-Path $buildTls "lib\d8.jar"
$signJar  = Join-Path $buildTls "lib\apksigner.jar"
$javaExe  = Join-Path $jdk "java.exe"
$zipalign = Join-Path $buildTls "zipalign.exe"
$aapt     = Join-Path $buildTls "aapt.exe"
$javac    = Join-Path $jdk "javac.exe"
$keytool  = Join-Path $jdk "keytool.exe"

foreach ($t in @($aapt2,$d8Jar,$signJar,$javaExe,$zipalign,$aapt,$javac,$keytool,$platform)) {
    if (-not (Test-Path $t)) { throw "No se encontro: $t" }
}

$src   = Join-Path $here "app\src\main"
$out   = Join-Path $here "build"
$genR  = Join-Path $out "gen"
$objs  = Join-Path $out "classes"
$flat  = Join-Path $out "res-compiled"

Remove-Item $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $out,$genR,$objs,$flat | Out-Null

Write-Host "[1/7] Compilando recursos..." -ForegroundColor Cyan
& $aapt2 compile --dir (Join-Path $src "res") -o (Join-Path $flat "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile fallo" }

Write-Host "[2/7] Enlazando recursos y empaquetando assets..." -ForegroundColor Cyan
$baseApk = Join-Path $out "base.apk"
& $aapt2 link `
    -o $baseApk `
    -I $platform `
    --manifest (Join-Path $src "AndroidManifest.xml") `
    -A (Join-Path $src "assets") `
    --java $genR `
    --min-sdk-version 26 `
    --target-sdk-version 34 `
    --version-code 1 `
    --version-name "1.0" `
    (Join-Path $flat "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 link fallo" }

Write-Host "[3/7] Compilando Java..." -ForegroundColor Cyan
$javaFiles = @()
$javaFiles += (Get-ChildItem (Join-Path $src "java") -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$javaFiles += (Get-ChildItem $genR -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$argFile = Join-Path $out "javac.args"
# Sin BOM: javac lo interpretaria como parte del primer nombre de archivo.
$noBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($argFile, ($javaFiles -join "`n"), $noBom)
# source/target 11: es el bytecode que el d8 de build-tools 34 digiere sin
# problemas (con 17 revienta con un NPE interno). Sin -bootclasspath porque el
# JDK 9+ lo prohibe; android.jar va en el classpath y resuelve las clases android.*.
& $javac -source 11 -target 11 -nowarn -encoding UTF-8 `
    -classpath $platform -d $objs "@$argFile"
if ($LASTEXITCODE -ne 0) { throw "javac fallo" }

Write-Host "[4/7] Convirtiendo a DEX..." -ForegroundColor Cyan
$classFiles = Get-ChildItem $objs -Recurse -Filter *.class | ForEach-Object { $_.FullName }
$dexArgs = Join-Path $out "d8.args"
[System.IO.File]::WriteAllText($dexArgs, ($classFiles -join "`n"), $noBom)
& $javaExe -cp $d8Jar com.android.tools.r8.D8 --min-api 26 --lib $platform --output $out "@$dexArgs"
if ($LASTEXITCODE -ne 0) { throw "d8 fallo" }

Write-Host "[5/7] Agregando classes.dex al APK..." -ForegroundColor Cyan
Push-Location $out
try {
    & $aapt add -f "base.apk" "classes.dex" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "aapt add fallo" }
} finally { Pop-Location }

Write-Host "[6/7] Alineando..." -ForegroundColor Cyan
$alignedApk = Join-Path $out "peldano-aligned.apk"
& $zipalign -f -p 4 $baseApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw "zipalign fallo" }

Write-Host "[7/7] Firmando..." -ForegroundColor Cyan
$ks = Join-Path $env:USERPROFILE ".android\debug.keystore"
if (-not (Test-Path $ks)) {
    Write-Host "      (creando keystore de depuracion)" -ForegroundColor DarkGray
    New-Item -ItemType Directory -Force -Path (Split-Path $ks) | Out-Null
    & $keytool -genkeypair -v -keystore $ks -storepass android -keypass android `
        -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10950 `
        -dname "CN=Android Debug,O=Android,C=US" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "keytool fallo" }
}
$finalApk = Join-Path $here "peldano.apk"
& $javaExe -jar $signJar sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --ks-key-alias androiddebugkey --out $finalApk $alignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner fallo" }

& $javaExe -jar $signJar verify --print-certs $finalApk | Select-Object -First 2

$kb = [math]::Round((Get-Item $finalApk).Length / 1KB, 1)
Write-Host ""
Write-Host "LISTO -> $finalApk ($kb KB)" -ForegroundColor Green
