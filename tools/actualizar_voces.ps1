# Arma el paquete de voces de los saqueadores desde esta carpeta.
# Cada subcarpeta ("4 - contacto", "6 - recarga", ...) es una situación. Los audios que empiezan con "_" se ignoran.
# Resultado: <instancia de CurseForge>\kubejs\assets\saqueadores  (en el juego: F3+T para recargar)

$ErrorActionPreference = 'Stop'
$voces = $PSScriptRoot
$instancia = Join-Path $env:USERPROFILE 'curseforge\minecraft\Instances\Backup 4'
$destino = Join-Path $instancia 'kubejs\assets\saqueadores'

function Pausa { Write-Host ''; Read-Host 'Apretá Enter para cerrar' | Out-Null }

if (-not (Test-Path $instancia)) {
    Write-Host "No encuentro la instancia de CurseForge en: $instancia" -ForegroundColor Red
    Write-Host 'Abrí este archivo con el Bloc de notas y corregí la línea que empieza con $instancia.'
    Pausa; exit 1
}

if (-not (Get-Command ffmpeg -ErrorAction SilentlyContinue)) {
    Write-Host 'Falta ffmpeg (el programa que convierte los audios). Lo instalo con winget...' -ForegroundColor Yellow
    winget install --id Gyan.FFmpeg -e --accept-source-agreements --accept-package-agreements
    $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')
    if (-not (Get-Command ffmpeg -ErrorAction SilentlyContinue)) {
        Write-Host 'No se pudo instalar ffmpeg. Cerrá esta ventana, abrila de nuevo y probá otra vez.' -ForegroundColor Red
        Pausa; exit 1
    }
}

$situaciones = @('charla', 'sospecha', 'falsa_alarma', 'contacto', 'combate', 'recarga', 'granada', 'herido',
                 'companero_caido', 'muerte', 'te_mato',
                 'jugador_parte_rota', 'jugador_poca_vida', 'jugador_curado')
$extensiones = @('.mp3', '.m4a', '.wav', '.ogg', '.aac', '.flac', '.opus', '.wma', '.mp4')
$filtro = 'silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05,areverse,' +
          'silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05,areverse,' +
          'loudnorm=I=-16:TP=-1.5:LRA=11'

function Normalizar([string]$nombre) {
    $n = $nombre -replace '^\s*\d+\s*-\s*', ''
    $n = $n.Trim().ToLowerInvariant().Normalize([Text.NormalizationForm]::FormD)
    $n = $n -replace '\p{Mn}', ''
    return ($n -replace '[^a-z0-9]+', '_').Trim('_')
}

$carpetaVoz = Join-Path $destino 'sounds\voz'
if (Test-Path $carpetaVoz) { Remove-Item -Recurse -Force $carpetaVoz }
New-Item -ItemType Directory -Force $destino | Out-Null

$entradas = New-Object System.Collections.Generic.List[string]
$total = 0
foreach ($carpeta in Get-ChildItem -LiteralPath $voces -Directory | Sort-Object Name) {
    $sit = Normalizar $carpeta.Name
    if ($situaciones -notcontains $sit) { continue }
    $archivos = @(Get-ChildItem -LiteralPath $carpeta.FullName -File |
        Where-Object { ($extensiones -contains $_.Extension.ToLowerInvariant()) -and -not $_.Name.StartsWith('_') } |
        Sort-Object Name)
    if ($archivos.Count -eq 0) { continue }
    $dir = Join-Path $carpetaVoz $sit
    New-Item -ItemType Directory -Force $dir | Out-Null
    $nombres = New-Object System.Collections.Generic.List[string]
    foreach ($a in $archivos) {
        $i = $nombres.Count + 1
        $salida = Join-Path $dir "$i.ogg"
        & ffmpeg -y -loglevel error -i $a.FullName -vn -ac 1 -ar 44100 -af $filtro -c:a libvorbis -q:a 5 $salida
        if ($LASTEXITCODE -ne 0) {
            Write-Host "  No se pudo convertir: $($a.Name)" -ForegroundColor Red
            continue
        }
        $nombres.Add("        { `"name`": `"saqueadores:voz/$sit/$i`" }")
    }
    if ($nombres.Count -gt 0) {
        $lista = $nombres -join ",`n"
        $entradas.Add("  `"voz.$sit`": {`n    `"sounds`": [`n$lista`n    ],`n    `"subtitle`": `"subtitles.saqueadores.voz.$sit`"`n  }")
        Write-Host ("{0,-16} {1} audios" -f $sit, $nombres.Count)
        $total += $nombres.Count
    }
}

$json = "{`n" + ($entradas -join ",`n") + "`n}`n"
[IO.File]::WriteAllText((Join-Path $destino 'sounds.json'), $json, (New-Object Text.UTF8Encoding $false))

Write-Host ''
Write-Host "Listo: $total audios en el paquete de voces." -ForegroundColor Green
Write-Host 'Si el juego está abierto, apretá F3+T para recargar los sonidos.'
Pausa
