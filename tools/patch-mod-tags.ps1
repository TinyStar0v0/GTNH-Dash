$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = 'C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard'

# 1) bundle tagged images
$dst = Join-Path $root 'src\assets\gtnhdash\machines\zh'
Remove-Item $dst -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $dst | Out-Null
Copy-Item (Join-Path $root 'assets\machines\zh\*.png') $dst -Force
Write-Output ("bundled " + (Get-ChildItem $dst -Filter *.png).Count)

# 2) MachineView.mod
$mv = Join-Path $root 'src\com\gtnhdash\data\MachineView.java'
$t = [System.IO.File]::ReadAllText($mv)
if (-not $t.Contains('public String mod')) {
    $t = $t.Replace('    public String category = "electric";', '    public String category = "electric";' + "`n" + '    /** Mod tag: gt / gtnl / tst / gtsr, used to pick the right art for duplicate names. */' + "`n" + '    public String mod = "";')
    [System.IO.File]::WriteAllText($mv, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'MachineView patched'
}

# 3) MachineService: derive the tag from the class code source, and emit it
$ms = Join-Path $root 'src\com\gtnhdash\data\MachineService.java'
$t = [System.IO.File]::ReadAllText($ms)
if (-not $t.Contains('modTag')) {
    $helper = @'
    /** Which GTNH addon a machine class comes from, based on the jar it was loaded from. */
    private static String modTag(IMetaTileEntity mte) {
        try {
            java.security.CodeSource cs = mte.getClass().getProtectionDomain().getCodeSource();
            if (cs == null || cs.getLocation() == null) return "";
            String jar = cs.getLocation().toString().toLowerCase();
            if (jar.contains("gtsr")) return "gtsr";
            if (jar.contains("sciencenotleisure")) return "gtnl";
            if (jar.contains("twistspace") || jar.contains("gtnhcommunitymod")) return "tst";
            if (jar.contains("gregtech")) return "gt";
        } catch (Throwable ignored) {}
        return "";
    }

'@
    $t = $t.Replace('    private static MachineView read(', $helper + '    private static MachineView read(')
    $t = $t.Replace('        v.category = v.voltage <= 0', '        v.mod = modTag(imte);' + "`n" + '        v.category = v.voltage <= 0')
    [System.IO.File]::WriteAllText($ms, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'MachineService patched'
}

# 4) payload: expose mod
$ds = Join-Path $root 'src\com\gtnhdash\data\DashboardState.java'
$t = [System.IO.File]::ReadAllText($ds)
if (-not $t.Contains('o.put("mod"')) {
    $t = $t.Replace('        o.put("category", m.category);', '        o.put("category", m.category);' + "`n" + '        o.put("mod", m.mod);')
    [System.IO.File]::WriteAllText($ds, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'payload patched'
}

# 5) icon endpoint: tagged file first
$w = Join-Path $root 'src\com\gtnhdash\web\WebServer.java'
$t = [System.IO.File]::ReadAllText($w)
$anchor = '            String zhName = stringParam(ex, "zh");'
if ($t.Contains($anchor) -and -not $t.Contains('zh__')) {
    $ins = @'
            String modTag = stringParam(ex, "mod");
'@
    $t = $t.Replace($anchor, $anchor + "`n" + $ins)
    $tagTry = @'
                if (zhName != null && !zhName.isEmpty() && modTag != null && !modTag.isEmpty()) {
                    byte[] tagged = readResource("/assets/gtnhdash/machines/zh/" + zhName + "__" + modTag + ".png");
                    if (tagged != null) {
                        send(ex, 200, "image/png", tagged, true);
                        return;
                    }
                }
'@
    $t = $t.Replace($anchor, $tagTry + $anchor)
    [System.IO.File]::WriteAllText($w, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'icon endpoint patched'
}

# 6) UI: pass the mod tag
$js = Join-Path $root 'src\assets\gtnhdash\web\app.js'
$t = [System.IO.File]::ReadAllText($js)
if (-not $t.Contains('&mod=')) {
    $t = $t.Replace('&zh=${encodeURIComponent(m.nameZh || '''')}', '&zh=${encodeURIComponent(m.nameZh || '''')}&mod=${encodeURIComponent(m.mod || '''')}')
    [System.IO.File]::WriteAllText($js, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'app.js patched'
}
Write-Output 'done'
