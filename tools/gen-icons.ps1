param(
  [string]$GtJar = "C:\Users\lenovo\AppData\Roaming\PrismLauncher\instances\GT_New_Horizons_2.9.2_Java_17-26\.minecraft\mods\gregtech-5.09.54.277.jar",
  [string]$Out   = "..\src\assets\gtnhdash\icons.json"
)
$ErrorActionPreference = "Stop"
$tmp = Join-Path $env:TEMP "gtclasses-gen"
Remove-Item $tmp -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $tmp | Out-Null
$all = & jar tf $GtJar
$entries = $all | Where-Object { $_ -match '^gregtech/(common/tileentities/machines/multi|api/metatileentity/implementations)/MTE[^$]*\.class$' }
$iconsets = @{}
$all | Where-Object { $_ -match '^assets/gregtech/textures/blocks/iconsets/.+\.png$' } | ForEach-Object {
  $iconsets[($_ -replace '^assets/gregtech/textures/blocks/iconsets/','')] = $true
}
$map = [ordered]@{}
$enc = [System.Text.Encoding]::GetEncoding(28591)
foreach ($e in $entries) {
  Push-Location $tmp; & jar xf $GtJar $e 2>$null; Pop-Location
  $file = Join-Path $tmp ($e -replace '/','\')
  if (-not (Test-Path $file)) { continue }
  $text = $enc.GetString([System.IO.File]::ReadAllBytes($file))
  $chosen = $null
  foreach ($m in [regex]::Matches($text, 'OVERLAY_FRONT_[A-Z0-9_]+')) {
    $n = $m.Value
    if ($n -match '_(ACTIVE|GLOW|STUCK|INACTIVE|OFF|ON)$') { continue }
    if ($iconsets.ContainsKey("$n.png")) { $chosen = $n; break }
  }
  if (-not $chosen) { continue }
  $map[[System.IO.Path]::GetFileNameWithoutExtension($e)] = "blocks/iconsets/$chosen.png"
}
$json = $map | ConvertTo-Json -Depth 3
[System.IO.File]::WriteAllText((Resolve-Path $Out), $json, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "wrote $($map.Count) entries to $Out"