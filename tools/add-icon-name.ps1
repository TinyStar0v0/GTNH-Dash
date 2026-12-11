$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = 'C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard'

# 1) Lang: remember the English name for every translation key
$f = Join-Path $root 'src\com\gtnhdash\data\Lang.java'
$t = [System.IO.File]::ReadAllText($f)
if (-not $t.Contains('KEY2EN')) {
    $t = $t.Replace('    private static final Map<String, String> NORM2ZH = new HashMap<String, String>();',
        '    private static final Map<String, String> NORM2ZH = new HashMap<String, String>();' + "`n" +
        '    /** translation key -> English name (used to derive texture paths). */' + "`n" +
        '    private static final Map<String, String> KEY2EN = new HashMap<String, String>();')
    $t = $t.Replace('            EN2ZH.put(cleanEn.toLowerCase(), cleanZh);',
        '            EN2ZH.put(cleanEn.toLowerCase(), cleanZh);' + "`n" +
        '            KEY2EN.put(e.getKey(), cleanEn);')
    $t = $t.Replace('    private static String norm(String value) {',
        '    /** English display name for a translation key, or null. */' + "`n" +
        '    public static String en(String key) {' + "`n" +
        '        if (key == null || key.isEmpty()) return null;' + "`n" +
        '        ensureLoaded();' + "`n" +
        '        String en = KEY2EN.get(key);' + "`n" +
        '        return en == null || en.isEmpty() ? null : en;' + "`n" +
        '    }' + "`n`n" +
        '    private static String norm(String value) {')
    [System.IO.File]::WriteAllText($f, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'Lang patched'
}

# 2) MachineView: carry the English name for icon lookup
$f = Join-Path $root 'src\com\gtnhdash\data\MachineView.java'
$t = [System.IO.File]::ReadAllText($f)
if (-not $t.Contains('iconName')) {
    $t = $t.Replace('    public String mod = "";', '    public String mod = "";' + "`n" +
        '    /** English name, used to derive texture paths (the client may be localised). */' + "`n" +
        '    public String iconName = "";')
    [System.IO.File]::WriteAllText($f, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'MachineView patched'
}

# 3) MachineService: resolve iconName from the translation key
$f = Join-Path $root 'src\com\gtnhdash\data\MachineService.java'
$t = [System.IO.File]::ReadAllText($f)
if (-not $t.Contains('iconName')) {
    $t = $t.Replace('        v.mod = modTag(imte);',
        '        v.mod = modTag(imte);' + "`n" +
        '        v.iconName = Lang.en(key);' + "`n" +
        '        if (v.iconName == null || v.iconName.isEmpty()) v.iconName = v.name;')
    [System.IO.File]::WriteAllText($f, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'MachineService patched'
}

# 4) payload
$f = Join-Path $root 'src\com\gtnhdash\data\DashboardState.java'
$t = [System.IO.File]::ReadAllText($f)
if (-not $t.Contains('iconName')) {
    $t = $t.Replace('        o.put("mod", m.mod);', '        o.put("mod", m.mod);' + "`n" +
        '        o.put("iconName", m.iconName);')
    [System.IO.File]::WriteAllText($f, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'payload patched'
}

# 5) UI: use the English name for texture-path derivation
$f = Join-Path $root 'src\assets\gtnhdash\web\app.js'
$t = [System.IO.File]::ReadAllText($f)
if ($t.Contains('&name=${encodeURIComponent(m.name || '''')}')) {
    $t = $t.Replace('&name=${encodeURIComponent(m.name || '''')}', '&name=${encodeURIComponent(m.iconName || m.name || '''')}')
    [System.IO.File]::WriteAllText($f, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'app.js patched'
}
Write-Output 'done'
