# Empaqueta entrenamiento.html (que es solo el cuerpo, para el artifact) como una
# pagina HTML completa e instalable en Android: index.html dentro de la carpeta pwa/.
#
# Uso:  powershell -ExecutionPolicy Bypass -File build-pwa.ps1

$ErrorActionPreference = "Stop"

$here    = Split-Path -Parent $MyInvocation.MyCommand.Path
$source  = Join-Path $here "entrenamiento.html"
$outDir  = Join-Path $here "pwa"
$outFile = Join-Path $outDir "index.html"

if (-not (Test-Path $source)) { throw "No se encontro $source" }
if (-not (Test-Path $outDir)) { New-Item -ItemType Directory -Force -Path $outDir | Out-Null }

$body = Get-Content -Raw -Encoding UTF8 $source

# El <title> vive en el cuerpo (lo exige el artifact); lo movemos al <head>.
$title = "Peldaño"
$m = [regex]::Match($body, '(?s)<title>(.*?)</title>')
if ($m.Success) {
    $title = $m.Groups[1].Value.Trim()
    $body  = $body.Remove($m.Index, $m.Length)
}

$head = @"
<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="theme-color" content="#edf0ee" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#0e110f" media="(prefers-color-scheme: dark)">
<meta name="description" content="Registro de fuerza, cardio y escalada, con nutricion, perfil y plan semanal.">
<meta name="mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-status-bar-style" content="black-translucent">
<meta name="apple-mobile-web-app-title" content="Peldaño">
<link rel="manifest" href="manifest.json">
<link rel="icon" type="image/png" sizes="192x192" href="icon-192.png">
<link rel="apple-touch-icon" href="icon-192.png">
<title>$title</title>
<style>
  /* Reset minimo: el artifact lo trae de fabrica, la version standalone no. */
  *, *::before, *::after { box-sizing: border-box; }
  html { -webkit-text-size-adjust: 100%; }
  body { margin: 0; }
  img, svg { max-width: 100%; }
  button, input, select, textarea { font-family: inherit; font-size: 100%; }
</style>
</head>
<body>
"@

$tail = @"

<script>
// Registra el service worker: sin el, la app no se instala ni funciona sin senal.
// Solo aplica servida por http(s); dentro del APK corre desde file:// y no hace falta.
if ("serviceWorker" in navigator && location.protocol.indexOf("http") === 0) {
  window.addEventListener("load", function () {
    navigator.serviceWorker.register("sw.js").catch(function (e) {
      console.warn("No se pudo registrar el service worker:", e);
    });
  });
}
</script>
</body>
</html>
"@

$html = $head + $body.TrimStart([char]0xFEFF, ' ', "`r", "`n", "`t") + $tail
# UTF-8 sin BOM: el <meta charset> ya declara la codificacion.
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($outFile, $html, $utf8NoBom)

$kb = [math]::Round((Get-Item $outFile).Length / 1KB, 1)
Write-Output "OK  ->  $outFile  ($kb KB)"
Get-ChildItem $outDir | Select-Object Name, @{n="KB";e={[math]::Round($_.Length/1KB,1)}} | Format-Table -AutoSize
