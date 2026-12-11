/* ---------------------------------------------------------------- 电量 page */

function energySample() {
  const d = S.data;
  if (!d) return null;
  const gen = (d.summary && d.summary.gen) || 0;
  const use = (d.summary && d.summary.euT) || 0;
  return { t: Date.now(), gen: gen, use: use };
}

function pushEnergySample() {
  const s = energySample();
  if (!s) return;
  if (!S.eHist) S.eHist = [];
  const last = S.eHist[S.eHist.length - 1];
  if (last && s.t - last.t < 1500) return;   // one point per poll at most
  S.eHist.push(s);
  while (S.eHist.length > 240) S.eHist.shift();
}

function renderEnergy(view) {
  view.innerHTML = `
    ${''}
    <div class="card">
      <h2>发电量 / 耗电量趋势 <span class="dim small" id="en-note"></span></h2>
      <div class="chart-box" style="height:240px"><canvas id="en-chart"></canvas></div>
      <div class="chart-legend">
        <span><i style="background:#3fb950"></i>发电 EU/t</span>
        <span><i style="background:#ffb02e"></i>耗电 EU/t</span>
      </div>
    </div>
    <div class="card" style="margin-top:14px">
      <h2>发电机器 <span class="dim small" id="en-count"></span></h2>
      <div id="en-table"></div>
    </div>`;

  S.update = function () {
    pushEnergySample();
    drawEnergyChart();
    const rows = (S.data.machines || [])
      .filter((m) => (m.gen || 0) > 0)
      .sort((a, b) => b.gen - a.gen);
    const host = document.getElementById('en-table');
    if (!host) return;
    host.innerHTML = rows.length
      ? `<div class="table-wrap"><table><thead><tr>
          <th>机器</th><th class="num">发电 EU/t</th><th>电压</th><th>位置</th><th>状态</th>
        </tr></thead><tbody>${rows
          .map(
            (m) => `<tr>
              <td>${esc(m.nameZh || m.name)}</td>
              <td class="num mono">${fmtInt(m.gen)}</td>
              <td>${esc(m.tierName || '-')}</td>
              <td class="dim">DIM ${m.dim} · ${m.x}, ${m.y}, ${m.z}</td>
              <td>${(STATUS[m.status] || STATUS.idle).label}</td>
            </tr>`,
          )
          .join('')}</tbody></table></div>`
      : `<div class="empty-state"><b>没有检测到发电机器</b>燃气/蒸汽/太阳能等发电机运行时才会出现在这里。</div>`;
    const c = document.getElementById('en-count');
    if (c) c.textContent = rows.length + ' 台';
    const note = document.getElementById('en-note');
    if (note) note.textContent = '总发电 ' + fmtInt((S.data.summary && S.data.summary.gen) || 0) + ' EU/t';
  };
  S.update();
}

function drawEnergyChart() {
  const cv = document.getElementById('en-chart');
  if (!cv || !S.eHist || !S.eHist.length) return;
  const dpr = window.devicePixelRatio || 1;
  const w = cv.parentElement.clientWidth;
  const h = cv.parentElement.clientHeight;
  cv.width = w * dpr;
  cv.height = h * dpr;
  const g = cv.getContext('2d');
  g.setTransform(dpr, 0, 0, dpr, 0, 0);
  g.clearRect(0, 0, w, h);

  const data = S.eHist;
  const max = Math.max(1, ...data.map((p) => Math.max(p.gen, p.use)));
  const pad = 8;
  const xs = (i) => pad + (i * (w - pad * 2)) / Math.max(1, data.length - 1);
  const ys = (v) => h - pad - (v / max) * (h - pad * 2);

  g.strokeStyle = 'rgba(255,255,255,0.08)';
  g.lineWidth = 1;
  for (let i = 0; i <= 4; i++) {
    const y = pad + (i * (h - pad * 2)) / 4;
    g.beginPath(); g.moveTo(pad, y); g.lineTo(w - pad, y); g.stroke();
  }

  const line = (key, color) => {
    g.strokeStyle = color;
    g.fillStyle = color;
    g.lineWidth = 2;
    g.beginPath();
    data.forEach((p, i) => (i ? g.lineTo(xs(i), ys(p[key])) : g.moveTo(xs(i), ys(p[key]))));
    g.stroke();
    g.lineTo(xs(data.length - 1), h - pad);
    g.lineTo(xs(0), h - pad);
    g.closePath();
    g.globalAlpha = 0.12;
    g.fill();
    g.globalAlpha = 1;
  };
  line('gen', '#3fb950');
  line('use', '#ffb02e');
}
