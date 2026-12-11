$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = 'C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard'
$w = Join-Path $root 'src\com\gtnhdash\web\WebServer.java'
$t = [System.IO.File]::ReadAllText($w)

$oldExport = @'
                byte[] png = loadIcon(key, null, itemId, com.gtnhdash.mc.Mc.damage(form));
                if (png == null || png.length == 0) continue;
'@
$newExport = @'
                byte[] png = null;
                try {
                    if (com.gtnhdash.mc.ClientIcons.available()) {
                        String clientPath = com.gtnhdash.mc.ClientIcons.resolve(itemId,
                            com.gtnhdash.mc.Mc.damage(form));
                        if (clientPath != null) png = readResource(clientPath);
                    }
                } catch (Throwable ignored) {}
                if (png == null) png = loadIcon(key, null, itemId, com.gtnhdash.mc.Mc.damage(form));
                if (png == null || png.length == 0) continue;
'@
if ($t.Contains($oldExport)) {
    $t = $t.Replace($oldExport, $newExport)
    Write-Output 'export patched'
} else {
    Write-Output 'export anchor NOT found'
}

$oldLoad = @'
    private static byte[] loadIcon(String machine, String machineName, String id, int meta) {
'@
$newLoad = @'
    private static byte[] loadIcon(String machine, String machineName, String id, int meta) {
        try {
            if (com.gtnhdash.mc.ClientIcons.available()) {
                String clientPath = com.gtnhdash.mc.ClientIcons.resolve(id, meta);
                if (clientPath != null) {
                    byte[] byClient = readResource(clientPath);
                    if (byClient != null) return byClient;
                }
            }
        } catch (Throwable ignored) {}
'@
if ($t.Contains($oldLoad)) {
    $t = $t.Replace($oldLoad, $newLoad)
    Write-Output 'loadIcon patched'
} else {
    Write-Output 'loadIcon anchor NOT found'
}

[System.IO.File]::WriteAllText($w, $t, (New-Object System.Text.UTF8Encoding($false)))
Write-Output 'written'
