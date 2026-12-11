function renderExtras() {
  const d = S.data;
  if (!d) return;
  const srv = d.server || {};
  const net = d.network || {};
  const box = document.getElementById("ov-server");
  if (box) {
    const minutes = net.eut > 0 && net.eu > 0 ? Math.floor(net.eu / net.eut / 60) : -1;
    let rt = "—";
    if (minutes > 0) {
      if (minutes >= 2880) rt = Math.floor(minutes / 1440) + " 天 " + Math.floor((minutes % 1440) / 60) + " 小时";
      else if (minutes >= 120) rt = Math.floor(minutes / 60) + " 小时 " + (minutes % 60) + " 分";
      else rt = minutes + " 分钟";
    }
    const low = minutes > 0 && minutes < 10;
    box.innerHTML =
      '<div class="kv-grid">' +
      '<div><span>内存</span><b>' + fmtMB(srv.memUsedMB) + ' / ' + fmtMB(srv.memMaxMB) + '</b></div>' +
      '<div><span>已加载区块</span><b>' + (srv.chunks == null ? '-' : srv.chunks) + '</b></div>' +
      '<div><span>实体</span><b>' + (srv.entities == null ? '-' : srv.entities) + '</b></div>' +
      '<div><span>TPS</span><b>' + (srv.tps == null ? '-' : srv.tps) + '</b></div>' +
      '<div><span>电网续航</span><b class="' + (low ? 'neg' : '') + '">' + rt + '</b></div>' +
      '<div><span>在线</span><b>' + (srv.players == null ? 0 : srv.players) + '</b></div>' +
      '</div>';
  }
  const al = document.getElementById("ov-alerts");
  if (al) {
    const list = (d.alerts || []).slice(-8).reverse();
    if (!list.length) {
      al.innerHTML = '<div class="dim small">暂无告警。跳电、断电停机、卡死都会记录在这里。</div>';
    } else {
      al.innerHTML =
        '<div class="alert-list">' +
        list.map(function (a) {
          var t = new Date(a.at).toLocaleTimeString("zh-CN", { hour12: false });
          return '<div class="alert-row"><span class="alert-time">' + t + '</span>' +
            '<b>' + esc(a.name) + '</b><span class="alert-reason">' + esc(a.reason) + '</span>' +
            '<span class="dim">DIM ' + a.dim + ' · ' + a.x + ', ' + a.y + ', ' + a.z + '</span></div>';
        }).join('') +
        '</div>';
    }
    const cnt = document.getElementById("ov-alert-count");
    if (cnt) cnt.textContent = (d.alerts || []).length + " 条";
  }
}
