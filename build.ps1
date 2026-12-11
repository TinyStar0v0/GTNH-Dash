param(
    [string]$Instance = "C:\Users\lenovo\AppData\Roaming\PrismLauncher\instances\GT_New_Horizons_2.9.2_Java_17-26\.minecraft",
    [string]$JdkHome  = "D:\zulu25",
    [string]$Tools    = "",
    [string]$Version  = "1.0.0",
    [switch]$Install
)

$ErrorActionPreference = "Stop"
$root  = Split-Path -Parent $MyInvocation.MyCommand.Path
$out   = Join-Path $root "out"
$stage = Join-Path $root "stage"
$jarPath = Join-Path $root "gtnhdash-$Version.jar"

if (-not (Test-Path "$JdkHome\bin\javac.exe")) { throw "javac not found: $JdkHome\bin\javac.exe" }
$mods = Join-Path $Instance "mods"
if (-not (Test-Path $mods)) { throw "mods dir not found: $mods" }

# SRG-named Minecraft + Forge are needed because GTNH mods are published with SRG member names.
if (-not $Tools) {
    foreach ($candidate in @(
        (Join-Path $root "libs"),
        (Join-Path (Split-Path -Parent $root) "scterm\tools")
    )) {
        if (Test-Path (Join-Path $candidate "minecraft-1.7.10-srg.jar")) { $Tools = $candidate; break }
    }
}
if (-not $Tools -or -not (Test-Path (Join-Path $Tools "minecraft-1.7.10-srg.jar"))) {
    throw "minecraft-1.7.10-srg.jar not found. Pass -Tools <dir> with minecraft/forge SRG jars."
}
$mcJar    = Join-Path $Tools "minecraft-1.7.10-srg.jar"
$forgeJar = Join-Path $Tools "forge-1.7.10-srg.jar"

# Prism keeps libraries at <root>\libraries while the instance lives at <root>\instances\<name>\.minecraft,
# so probe a few parent levels instead of assuming one fixed depth.
$log4j = $null
foreach ($up in @("..\..\..", "..\..", "..\..\..\..")) {
    $probe = Join-Path $Instance "$up\libraries\org\apache\logging\log4j\log4j-api"
    if (Test-Path $probe) {
        $log4j = Get-ChildItem $probe -Recurse -Filter "*.jar" -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($log4j) { break }
    }
}
if (-not $log4j) { $log4j = Get-ChildItem $mods -Filter "log4j*.jar" -ErrorAction SilentlyContinue | Select-Object -First 1 }
if (-not $log4j) { throw "log4j-api jar not found (needed for org.apache.logging.log4j)" }

$cp = "$mcJar;$forgeJar;$($log4j.FullName);$mods\*"

# Mixin + Netty are needed to compile the Netty-pipeline sniffer (HTTP on the MC port).
$netty = Get-ChildItem "$Instance\..\..\libraries\io\netty\netty-all" -Recurse -Filter "netty-all-4.0.10.Final.jar" -ErrorAction SilentlyContinue |
    Select-Object -First 1
if ($netty) { $cp = "$cp;$($netty.FullName)" }
$unimixins = Get-ChildItem $mods -Filter "*unimixins*.jar" | Select-Object -First 1
if ($unimixins) { $cp = "$cp;$($unimixins.FullName)" }

Remove-Item $out, $stage -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $out, $stage | Out-Null

$files = Get-ChildItem (Join-Path $root "src") -Recurse -Filter *.java | ForEach-Object { $_.FullName }
Write-Host "compiling $($files.Count) file(s) against GTNH 2.9.2 classpath..."

& "$JdkHome\bin\javac.exe" --release 8 -nowarn -Xlint:none -encoding UTF-8 -cp $cp -d $out @files
if ($LASTEXITCODE -ne 0) { throw "javac failed with exit code $LASTEXITCODE" }

Copy-Item (Join-Path $out "com") (Join-Path $stage "com") -Recurse
Copy-Item (Join-Path $root "src\mcmod.info") (Join-Path $stage "mcmod.info") -Force
Copy-Item (Join-Path $root "src\mixins.gtnhdash.json") (Join-Path $stage "mixins.gtnhdash.json") -Force
Copy-Item (Join-Path $root "src\assets") $stage -Recurse

# Manifest must advertise the mixin config so UniMixins applies it.
$manifest = Join-Path $root "build-manifest.mf"
@(
    "Manifest-Version: 1.0",
    "MixinConfigs: mixins.gtnhdash.json",
    "FMLCorePluginContainsFMLMod: true",
    "ForceLoadAsMod: true"
) | Set-Content -Path $manifest -Encoding ASCII

Remove-Item $jarPath -Force -ErrorAction SilentlyContinue
& "$JdkHome\bin\jar.exe" cfm $jarPath $manifest -C $stage .
if ($LASTEXITCODE -ne 0) { throw "jar failed with exit code $LASTEXITCODE" }

Write-Host "built: $jarPath"

if ($Install) {
    $target = Join-Path $mods "gtnhdash-$Version.jar"
    Copy-Item $jarPath $target -Force
    Write-Host "installed: $target"
}
