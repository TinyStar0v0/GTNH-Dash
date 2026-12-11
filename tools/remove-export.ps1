$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = 'C:\Users\lenovo\Documents\deepseek-harness\default-workspace\gtnh-remote-dashboard'

# 1) settings: drop the export row
$js = Join-Path $root 'src\assets\gtnhdash\web\app.js'
$t = [System.IO.File]::ReadAllText($js)
$row = @'
        <div class="ui-row">
          <label class="small muted">图标导出</label>
          <a class="btn sm" href="/api/icons/export">下载 gtnhdash-icons.zip</a>
          <span class="dim small">解压后把 icons/*.png 放到服务器 config/gtnhdash-icons/</span>
        </div>
'@
if ($t.Contains($row)) {
    $t = $t.Replace($row, '')
    [System.IO.File]::WriteAllText($js, $t, (New-Object System.Text.UTF8Encoding($false)))
    Write-Output 'settings row removed'
} else {
    Write-Output 'settings row not found'
}

# 2) server: remove the export route
$w = Join-Path $root 'src\com\gtnhdash\web\WebServer.java'
$s = [System.IO.File]::ReadAllText($w)
$route = @'
        if ("/api/icons/export".equals(path)) {
            exportIcons(ex);
            return;
        }
'@
if ($s.Contains($route)) {
    $s = $s.Replace($route, '')
    Write-Output 'route removed'
} else {
    Write-Output 'route not found'
}

# 3) revert the client-first icon preference (it produced wrong sprites)
$clientBlock = @'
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
if ($s.Contains($clientBlock)) {
    $s = $s.Replace($clientBlock, '')
    Write-Output 'client-first reverted'
} else {
    Write-Output 'client block not found'
}
[System.IO.File]::WriteAllText($w, $s, (New-Object System.Text.UTF8Encoding($false)))
Write-Output 'done'
