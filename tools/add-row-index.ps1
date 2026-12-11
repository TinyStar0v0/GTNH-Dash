$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = 'C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard'

# 1) row index: 1-based row number -> cls + meta
$rows = Import-Csv (Join-Path $root 'docs\icon-filenames.csv') -Encoding UTF8
$out = New-Object System.Collections.ArrayList
$n = 0
foreach ($r in $rows) {
    $n++
    [void]$out.Add([pscustomobject]@{ row = $n; cls = $r.cls; meta = $r.meta; name_zh = $r.name_zh })
}
$out | Export-Csv (Join-Path $root 'docs\icon-index.csv') -NoTypeInformation -Encoding UTF8
$out | ForEach-Object { "row=$($_.row) cls=$($_.cls) meta=$($_.meta)" } | Set-Content (Join-Path $root 'src\assets\gtnhdash\icon-index.csv') -Encoding ASCII
Write-Output ("rows: " + $n)

# 2) loader class
$java = @'
package com.gtnhdash.data;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Maps "class|meta" to the 1-based row number of docs/icon-filenames.csv, so drop-in files can be named 1.png, 2.png, ... */
public final class IconIndex {

    private static final Map<String, Integer> ROWS = new HashMap<String, Integer>();
    private static boolean loaded;

    private IconIndex() {}

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        InputStream in = IconIndex.class.getResourceAsStream("/assets/gtnhdash/icon-index.csv");
        if (in == null) return;
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in, "UTF-8"));
            String line;
            boolean first = true;
            while ((line = r.readLine()) != null) {
                if (first) {
                    first = false;
                    continue;
                }
                String[] p = line.split(",");
                if (p.length < 3) continue;
                ROWS.put(p[1] + "|" + p[2], Integer.valueOf(p[0].trim()));
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {}
        }
    }

    /** 1-based row for a machine, or -1. */
    public static int rowFor(String cls, String meta) {
        ensureLoaded();
        Integer v = ROWS.get(cls + "|" + meta);
        return v == null ? -1 : v.intValue();
    }
}
'@
[System.IO.File]::WriteAllText((Join-Path $root 'src\com\gtnhdash\data\IconIndex.java'), $java, (New-Object System.Text.UTF8Encoding($false)))

# 3) use it in the icon endpoint
$w = Join-Path $root 'src\com\gtnhdash\web\WebServer.java'
$t = [System.IO.File]::ReadAllText($w)
if (-not $t.Contains('IconIndex.rowFor')) {
    $old = '            String drop = stringParam(ex, "machine");'
    $new = @'
            String drop = stringParam(ex, "machine");
            String dropMetaIdx = stringParam(ex, "meta");
            if (drop != null && dropMetaIdx != null) {
                int row = com.gtnhdash.data.IconIndex.rowFor(drop, dropMetaIdx);
                if (row > 0) {
                    File rf = new File(new File(cfg.file().getParentFile(), "gtnhdash-icons"), row + ".png");
                    if (rf.isFile()) {
                        send(ex, 200, "image/png", java.nio.file.Files.readAllBytes(rf.toPath()), true);
                        return;
                    }
                }
            }
'@
    $t = $t.Replace($old, $new)
    [System.IO.File]::WriteAllText($w, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'loader wired'
}
Write-Output 'done'
