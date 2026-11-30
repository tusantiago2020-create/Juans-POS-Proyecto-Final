# Restauración local H2. Nunca ejecutar con la aplicación activa.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
Add-Type -AssemblyName System.IO.Compression.FileSystem
$backupDir = if ($env:JUANS_BACKUP_DIR) { $env:JUANS_BACKUP_DIR } else { 'backups' }
$files = @(Get-ChildItem -LiteralPath $backupDir -File -Filter 'juans-backup-*.zip' | Sort-Object LastWriteTime -Descending)
if ($files.Count -eq 0) { throw 'No hay respaldos.' }
for ($i=0; $i -lt $files.Count; $i++) { Write-Host "$($i+1). $($files[$i].Name)" }
$choice = 0
if (-not [int]::TryParse((Read-Host 'Numero de copia'), [ref]$choice) -or $choice -lt 1 -or $choice -gt $files.Count) { throw 'Seleccion invalida.' }
if ((Read-Host 'Deten todos los procesos que usan H2. Escribe RESTAURAR para confirmar') -cne 'RESTAURAR') { throw 'Cancelado.' }
$port = if ($env:PORT) { [int]$env:PORT } else { 8080 }
if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) { throw 'Hay un servidor escuchando. Detenlo antes.' }
$dir = [IO.Path]::GetFullPath((Join-Path (Get-Location).Path 'datos'))
[IO.Directory]::CreateDirectory($dir) | Out-Null
$db = Join-Path $dir 'juans.mv.db'
if (Test-Path -LiteralPath $db) { $lock = [IO.File]::Open($db,'Open','ReadWrite','None'); $lock.Dispose() }
$tmp = Join-Path $dir ('restauracion-'+[Guid]::NewGuid().ToString()+'.tmp')
$zip = [IO.Compression.ZipFile]::OpenRead($files[$choice-1].FullName)
try {
 $entries = @($zip.Entries | Where-Object { $_.Name -eq 'juans.mv.db' -and $_.Length -gt 0 })
 if ($entries.Count -ne 1) { throw 'El ZIP no contiene una base juans.mv.db valida.' }
 [IO.Compression.ZipFileExtensions]::ExtractToFile($entries[0],$tmp,$false)
 if ((Get-Item -LiteralPath $tmp).Length -ne $entries[0].Length) { throw 'Longitud de archivo incorrecta.' }
} catch { Remove-Item -LiteralPath $tmp -Force -ErrorAction SilentlyContinue; throw } finally { $zip.Dispose() }
try {
 if (Test-Path -LiteralPath $db) {
  $prev = Join-Path $dir ('juans-antes-'+(Get-Date -Format 'yyyyMMdd-HHmmss')+'-'+[Guid]::NewGuid().ToString().Substring(0,8)+'.mv.db')
  [IO.File]::Replace($tmp,$db,$prev)
  Write-Host "Copia anterior conservada: $prev"
 } else { [IO.File]::Move($tmp,$db) }
 Write-Host 'Restauracion realizada. Inicia el programa y comprueba los registros.'
} finally { if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Force } }
