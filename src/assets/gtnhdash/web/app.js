'use strict';

/* ------------------------------------------------------------------ utils */

const $ = (sel, root = document) => (root || document).querySelector(sel);
const $$ = (sel, root = document) => Array.from((root || document).querySelectorAll(sel));

const PAGES = [
  { id: 'overview', label: '总览', icon: 'grid' },
  { id: 'grid', label: '电网', icon: 'bolt' },
  { id: 'energy', label: '电量', icon: 'battery' },
  { id: 'machines', label: '机器', icon: 'cog' },
  { id: 'ae', label: 'AE', icon: 'cube' },
  { id: 'players', label: '玩家', icon: 'user' },
  { id: 'modules', label: '模块', icon: 'plugin' },
  { id: 'settings', label: '设置', icon: 'gear' },
];

const ICONS = {
  // flat, stroke-only glyphs: every page keeps a distinct silhouette
  grid: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"><rect x="3.5" y="3.5" width="7" height="7" rx="1.2"/><rect x="13.5" y="3.5" width="7" height="7" rx="1.2"/><rect x="3.5" y="13.5" width="7" height="7" rx="1.2"/><rect x="13.5" y="13.5" width="7" height="7" rx="1.2"/></svg>',
  bolt: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"><path d="M13.5 2.5 5 13.5h5.5L9.5 21.5 19 10h-5.5z"/></svg>',
  battery: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"><rect x="2.5" y="7.5" width="16" height="9" rx="1.6"/><path d="M21 10.5v3"/><path d="M5.5 10.5v3M8.5 10.5v3M11.5 10.5v3" stroke-width="1.4"/></svg>',
  cog: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"><circle cx="12" cy="12" r="3.2"/><path d="M12 3v2.2M12 18.8V21M3 12h2.2M18.8 12H21M5.6 5.6l1.6 1.6M16.8 16.8l1.6 1.6M18.4 5.6l-1.6 1.6M7.2 16.8l-1.6 1.6"/></svg>',
  plugin: "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.7' stroke-linejoin='round' stroke-linecap='round'><path d='M19.44 7.85c-.05.32.06.65.29.88l1.57 1.57c.47.47.7 1.09.7 1.7s-.23 1.23-.7 1.7l-1.61 1.61a.98.98 0 0 1-.84.28c-.47-.07-.8-.48-.97-.93a2.5 2.5 0 1 0-3.21 3.21c.45.17.85.5.92.97a.98.98 0 0 1-.28.84l-1.61 1.61a2.4 2.4 0 0 1-3.41 0l-1.57-1.57a1.03 1.03 0 0 0-.88-.29c-.49.07-.84.5-1.02.97a2.5 2.5 0 1 1-3.24-3.24c.46-.18.89-.53.97-1.02a1.03 1.03 0 0 0-.29-.88L2.7 13.7A2.4 2.4 0 0 1 2 12c0-.62.24-1.23.71-1.7L4.23 8.77c.24-.24.58-.35.92-.3.51.08.88.53 1.07 1.01a2.5 2.5 0 1 0 3.26-3.26c-.48-.2-.93-.56-1.01-1.07-.05-.34.06-.68.3-.92l1.53-1.53A2.4 2.4 0 0 1 12 2c.62 0 1.23.24 1.7.71l1.57 1.57c.23.23.56.34.88.29.49-.07.84-.5 1.02-.97a2.5 2.5 0 1 1 3.24 3.24c-.46.18-.89.53-.97 1.02z'/></svg>",
  cube: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"><path d="M12 2.8 20 7.2v9.6L12 21.2 4 16.8V7.2z"/><path d="M4 7.2 12 11.6l8-4.4M12 11.6v9.6"/></svg>',
  user: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"><circle cx="12" cy="8" r="3.6"/><path d="M4.5 20.5c1.2-3.4 4-5.2 7.5-5.2s6.3 1.8 7.5 5.2"/></svg>',
  gear: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"><path d="M4 7h10M18 7h2M4 12h4M12 12h8M4 17h12M20 17h0"/><circle cx="16" cy="7" r="1.8"/><circle cx="10" cy="12" r="1.8"/><circle cx="18" cy="17" r="1.8"/></svg>',
};

const STATUS = {
  running: { label: '运行中', cls: 'running' },
  idle: { label: '待机', cls: 'idle' },
  stopped: { label: '已停机', cls: 'stopped' },
  unformed: { label: '结构未成型', cls: 'unformed' },
  disabled: { label: '停止运转', cls: 'stopped' },
  error: { label: '异常', cls: 'stopped' },
};

/** GT's shutdown reasons arrive in the server locale; map the known ids to Chinese. */
const SHUTDOWN_ZH = {
  power_loss: '电力不足（跳电）',
  powerloss: '电力不足（跳电）',
  structure_incomplete: '结构不完整',
  no_repair: '需要维修',
  no_turbine: '缺少涡轮',
  no_rotor: '缺少转子',
  item_output_failed: '输出堵塞',
  fluid_output_failed: '流体输出堵塞',
  pollution_fail: '污染超标',
  wind_low: '风力不足',
  wind_high: '风力过大',
  overheat_fail: '过热停机',
  insufficient_dynamo: '发电缓冲不足',
  critical_none: '严重故障',
  none: '正常停机',
};

function shutdownText(m) {
  const id = String(m.shutdownId || '').toLowerCase();
  if (SHUTDOWN_ZH[id]) return SHUTDOWN_ZH[id];
  return m.shutdown || '';
}

const WINDOWS = ['5 分钟', '1 小时', '8 小时', '24 小时', '7 天', '1 个月', '3 个月', '1 年'];

const S = {
  interval: Number(localStorage.getItem('gtnhdash.interval') || 2000),
  page: 'overview',
  data: null,
  session: null,
  error: null,
  fetching: false,
  lastUpdate: 0,
  filter: 'all',
  cat: 'all',
  query: '',
  dim: 'all',
  inv: null,
  window: 0,
  net: null,
  update: null,
  busy: false,
  view: localStorage.getItem('gtnhdash.view') || 'cards',
  alertSeq: null,
  sound: localStorage.getItem('gtnhdash.sound') !== '0',
};

function esc(v) {
  return String(v == null ? '' : v)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function fmtInt(n) {
  if (n == null || !isFinite(n)) return '0';
  return Math.round(n).toLocaleString('en-US');
}

function fmtShort(n) {
  const v = Number(n) || 0;
  const abs = Math.abs(v);
  if (abs >= 1e15) return (v / 1e15).toFixed(2) + 'Qa';
  if (abs >= 1e12) return (v / 1e12).toFixed(2) + 'T';
  if (abs >= 1e9) return (v / 1e9).toFixed(2) + 'B';
  if (abs >= 1e6) return (v / 1e6).toFixed(2) + 'M';
  if (abs >= 1e3) return (v / 1e3).toFixed(1) + 'K';
  return String(Math.round(v));
}

/** Exact EU from the JSON string (BigInteger-safe), with a short form for cards. */
function euText(raw) {
  if (raw == null || raw === '') return { exact: '0', short: '0' };
  try {
    const big = BigInt(raw);
    return { exact: big.toString().replace(/\B(?=(\d{3})+(?!\d))/g, ','), short: fmtShort(Number(big)) };
  } catch (e) {
    return { exact: String(raw), short: String(raw) };
  }
}

function fmtTicks(ticks) {
  const t = Math.max(0, Math.floor(Number(ticks) || 0));
  const totalSec = Math.floor(t / 20);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  const pad = (x) => String(x).padStart(2, '0');
  return h > 0 ? `${h}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`;
}

function fmtClock(ms) {
  if (!ms) return '-';
  const d = new Date(ms);
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}:${String(
    d.getSeconds(),
  ).padStart(2, '0')}`;
}

function pct(a, b) {
  if (!b || b <= 0) return 0;
  return Math.max(0, Math.min(100, (a / b) * 100));
}

function toast(msg, kind) {
  const t = $('#toast');
  t.textContent = msg;
  t.className = 'toast show ' + (kind || '');
  clearTimeout(toast._t);
  toast._t = setTimeout(() => {
    t.className = 'toast ' + (kind || '');
  }, 2600);
}

/* ------------------------------------------------------------------ api */

async function api(path, opts = {}) {
  const headers = Object.assign({ Accept: 'application/json' }, opts.headers || {});
  if ((opts.method || 'GET').toUpperCase() === 'POST') headers['X-GTNH-Dash'] = '1';
  const res = await fetch(
    path,
    Object.assign({ cache: 'no-store', credentials: 'same-origin' }, opts, { headers }),
  );
  if (res.status === 401) {
    const e = new Error('unauthorized');
    e.code = 401;
    throw e;
  }
  if (!res.ok) {
    const e = new Error('http ' + res.status);
    e.code = res.status;
    throw e;
  }
  return res.json();
}

async function loadSession() {
  try {
    S.session = await api('/api/session');
  } catch (e) {
    S.session = { authenticated: false, passwordConfigured: false, via: 'none' };
  }
  return S.session;
}

function setConn(ok, code) {
  const dot = $('#conn-dot');
  const txt = $('#conn-text');
  dot.className = 'dot ' + (ok ? 'ok' : 'bad');
  txt.textContent = ok ? '已连接 · ' + fmtClock(S.lastUpdate) : code === 401 ? '需要令牌' : '连接失败';
}

async function refresh(force) {
  if (S.fetching) return;
  if (!S.session || !S.session.authenticated) {
    // Do not re-render the login card on every poll: it would wipe what the user is typing.
    if (!$('#login-pass')) renderPage();
    return;
  }
  S.fetching = true;
  try {
    const t0 = performance.now();
    S.data = await api('/api/state');
    S.latency = Math.round(performance.now() - t0);
    S.error = null;
    S.lastUpdate = Date.now();
    setConn(true);
    const rev = S.data && S.data.revision;
    const same = rev != null && rev === S._lastRev;
    S._lastRev = rev;
    // identical payload: skip the DOM rebuild, keep the page responsive
    if (!same && (S.page !== 'settings' || !document.querySelector('.ui-card'))) {
      if (S.update) S.update(); else renderPage();
    }
    updateChrome();
    handleAlerts(S.data);
  } catch (e) {
    S.error = e.code === 401 ? 'unauthorized' : 'offline';
    setConn(false, e.code);
    if (e.code === 401) {
      renderPage();
    }
  } finally {
    S.fetching = false;
  }
}

/* ------------------------------------------------------------------ power-loss alerts */

let audioCtx = null;
let audioHinted = false;
let alarmEl = null;

function soundEnabled() {
  return S.sound !== false;
}

function alarmAudio() {
  if (!alarmEl) {
    alarmEl = new Audio('/sound/interrupt.ogg');
    alarmEl.preload = 'auto';
    alarmEl.volume = 0.75;
  }
  return alarmEl;
}

function ensureAudio() {
  try {
    audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
    if (audioCtx.state === 'suspended') audioCtx.resume();
  } catch (e) {
    /* no WebAudio */
  }
  // Unlock <audio> as well: a gesture is required before media may play.
  try {
    const el = alarmAudio();
    const p = el.play();
    if (p && p.then) {
      p.then(() => {
        el.pause();
        el.currentTime = 0;
      }).catch(() => {});
    }
  } catch (e) {}
  return audioCtx;
}

function synthAlarm() {
  const ctx = ensureAudio();
  if (!ctx || ctx.state === 'suspended') return;
  const now = ctx.currentTime;
  [880, 660, 440].forEach((freq, i) => {
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'square';
    osc.frequency.value = freq;
    const start = now + i * 0.18;
    gain.gain.setValueAtTime(0.0001, start);
    gain.gain.exponentialRampToValueAtTime(0.16, start + 0.015);
    gain.gain.exponentialRampToValueAtTime(0.0001, start + 0.17);
    osc.connect(gain).connect(ctx.destination);
    osc.start(start);
    osc.stop(start + 0.18);
  });
}

/** IC2 interrupt sound first; synthesized fallback if the file is missing or blocked. */
function playAlarm() {
  if (!soundEnabled()) return;
  try {
    const el = alarmAudio();
    el.currentTime = 0;
    const p = el.play();
    if (p && p.catch) {
      p.catch(() => {
        if (!audioHinted) {
          audioHinted = true;
          toast('点击页面任意处后，跳电音效才会响', 'err');
        }
        synthAlarm();
      });
    }
  } catch (e) {
    synthAlarm();
  }
}

function handleAlerts(data) {
  const seq = Number(data.alertSeq || 0);
  if (S.alertSeq === null) {
    S.alertSeq = seq;
    return;
  }
  if (seq <= S.alertSeq) return;
  const fresh = (data.alerts || []).filter((a) => Number(a.seq) > S.alertSeq);
  S.alertSeq = seq;
  if (!fresh.length) return;
  playAlarm();
  document.body.classList.add('alarm');
  setTimeout(() => document.body.classList.remove('alarm'), 1600);
  fresh.slice(-3).forEach((a) => {
    const reason = SHUTDOWN_ZH[String(a.shutdownId || '').toLowerCase()] || a.reason || '电力不足';
    toast(`⚡ 跳电：${a.name} · ${reason}`, 'err');
  });
}



function renderNav() {
  const counts = S.data && S.data.summary ? S.data.summary : null;
  $('#nav').innerHTML = PAGES.map((p) => {
    const badge =
      p.id === 'machines'
        ? `<span class="badge" data-count>${counts ? counts.running + '/' + counts.machines : ''}</span>`
        : '';
    return `<button data-page="${p.id}" class="${p.id === S.page ? 'active' : ''}">${ICONS[p.icon]}<span>${
      p.label
    }</span>${badge}</button>`;
  }).join('');
  $$('#nav button').forEach((b) =>
    b.addEventListener('click', () => {
      location.hash = '#/' + b.dataset.page;
    }),
  );
}

function updateChrome() {
  renderExtras();
  const d = S.data;
  $('#foot-version').textContent = d ? 'v' + d.server.modVersion : '-';
  $('#foot-source').textContent = d ? (d.server.gtswn ? 'GTSWN' : 'GT 原生') : '-';
  $('#foot-rev').textContent = d ? '#' + d.revision + ' · ' + fmtClock(d.generatedAt) : '-';
  const badge = $('#nav .badge[data-count]');
  if (badge) badge.textContent = d && d.summary ? d.summary.running + '/' + d.summary.machines : '';
}

function route() {
  S.animNext = true;
  const raw = location.hash.replace(/^#\/?/, '').trim();
  S.page = PAGES.some((p) => p.id === raw) || raw.indexOf('ext:') === 0 ? raw : 'overview';
  renderNav();
  if (S.page === 'settings') loadUi().then(renderPage); else renderPage();
  updateChrome();
}

/* ------------------------------------------------------------------ page shell */

function renderPage() {
  S.update = null;
  const meta = PAGES.find((p) => p.id === S.page);
  const title = meta ? meta.label : S.page.indexOf('ext:') === 0 ? '模块页面' : '面板';
  $('#page-title').textContent = title;
  $('#page-sub').textContent = subTitle();

  if (!S.session) {
    $('#view').innerHTML = `<div class="empty-state"><b>正在检查登录状态…</b></div>`;
    return;
  }
  if (!S.session.authenticated || S.error === 'unauthorized') {
    renderLogin();
    return;
  }

  const view = $('#view');
  if (view.dataset.cur !== S.page) {
    view.dataset.cur = S.page;
    view.dataset.modPage = '';
  }
  view.classList.remove('page-enter');
  void view.offsetWidth;
  if (!S.data) {
    view.innerHTML = `<div class="empty-state"><b>正在连接服务器面板…</b>如果长时间没有数据，请检查服务端是否已启动 web 服务。</div>`;
    return;
  }

  if (S.page === 'overview') renderOverview(view);
  else if (S.page === 'grid') renderGrid(view);
  else if (S.page === 'energy') renderEnergy(view);
  else if (S.page === 'machines') renderMachines(view);
  else if (S.page === 'ae') renderAe(view);
  else if (S.page === 'players') renderPlayers(view);
  else if (S.page === 'modules') renderModules(view);
  else if (S.page.indexOf('ext:') === 0) renderModulePage(view, S.page.slice(4));
  else renderSettings(view);

  if (S.update) S.update();
  if (S.page.indexOf('ext:') !== 0) view.classList.add('page-enter');
}

function subTitle() {
  if (!S.data) return '';
  const d = S.data;
  return `GTNH ${d.server.modVersion} · ${d.server.tps.toFixed(1)} TPS · ${d.server.players} 人在线`;
}

function renderLogin() {
  const s = S.session || {};
  const passwordMode = s.passwordConfigured;
  $('#view').innerHTML = `
    <div class="card" style="max-width:540px;margin:44px auto;padding:24px">
      <h2 style="margin-bottom:14px">登录面板</h2>
      ${
        passwordMode
          ? `<p class="dim small" style="margin:0 0 16px;line-height:1.7">输入服务端 <code class="inline">config/gtnhdash.cfg</code> 里的
             <code class="inline">security.password</code>。登录后浏览器只保留 HttpOnly Cookie，页面里不再需要令牌。</p>
             <div style="display:flex;gap:10px;align-items:center">
               <input type="password" id="login-pass" placeholder="面板密码" style="flex:1;padding:10px 12px" autofocus>
               <button class="btn primary" id="login-btn" style="padding:10px 22px">登录</button>
             </div>
             <div class="dim small" id="login-msg" style="margin-top:12px;min-height:16px"></div>`
          : `<p class="dim small" style="margin:0 0 12px;line-height:1.7">服务端没有设置 <code class="inline">security.password</code>，无法用密码登录。</p>
             <ul class="dim small" style="line-height:1.9;padding-left:18px;margin:0">
               <li>用一次 <code class="inline">http://地址:端口/?token=&lt;令牌&gt;</code> 打开，浏览器会自动登录并清掉地址里的令牌；</li>
               <li>或把来源 IP 加进 <code class="inline">security.allowIps</code>（如 <code class="inline">192.168.1.0/24</code>）；</li>
               <li>或在配置里设置 <code class="inline">security.password</code> 后重启。</li>
             </ul>`
      }
    </div>`;

  if (!passwordMode) return;
  const input = $('#login-pass');
  const btn = $('#login-btn');
  const submit = async () => {
    const msg = $('#login-msg');
    msg.textContent = '';
    btn.disabled = true;
    try {
      await api('/api/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ password: input.value }),
      });
      await loadSession();
      toast('已登录', 'ok');
      route();
      refresh(true);
    } catch (e) {
      msg.textContent =
        e.code === 429 ? '尝试过于频繁，请一分钟后再试。' : e.code === 401 ? '密码不正确。' : '登录失败：' + e.message;
      input.select();
    } finally {
      btn.disabled = false;
    }
  };
  btn.addEventListener('click', submit);
  input.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') submit();
  });
}

/* ------------------------------------------------------------------ charts */

function drawChart(canvas, points, opts = {}) {
  if (!canvas) return;
  const dpr = window.devicePixelRatio || 1;
  const rect = canvas.getBoundingClientRect();
  const w = Math.max(120, rect.width);
  const h = Math.max(80, rect.height);
  canvas.width = Math.floor(w * dpr);
  canvas.height = Math.floor(h * dpr);
  const ctx = canvas.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, w, h);
  if (!points || points.length < 2) {
    ctx.fillStyle = '#4d5a6a';
    ctx.font = '12px "Segoe UI", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(opts.empty || '暂无历史数据', w / 2, h / 2);
    return;
  }
  const pad = { l: 8, r: 8, t: 14, b: 18 };
  const ys = points.map((p) => p[1]);
  let min = Math.min(...ys);
  let max = Math.max(...ys);
  if (min === max) {
    min -= 1;
    max += 1;
  }
  const px = (i) => pad.l + (i / (points.length - 1)) * (w - pad.l - pad.r);
  const py = (v) => h - pad.b - ((v - min) / (max - min)) * (h - pad.t - pad.b);

  ctx.strokeStyle = '#1c2733';
  ctx.lineWidth = 1;
  for (let i = 0; i <= 4; i++) {
    const y = pad.t + (i / 4) * (h - pad.t - pad.b);
    ctx.beginPath();
    ctx.moveTo(pad.l, y);
    ctx.lineTo(w - pad.r, y);
    ctx.stroke();
  }

  const grad = ctx.createLinearGradient(0, pad.t, 0, h - pad.b);
  grad.addColorStop(0, 'rgba(255,176,46,0.30)');
  grad.addColorStop(1, 'rgba(255,176,46,0.02)');
  ctx.beginPath();
  ctx.moveTo(px(0), py(points[0][1]));
  for (let i = 1; i < points.length; i++) ctx.lineTo(px(i), py(points[i][1]));
  ctx.lineTo(px(points.length - 1), h - pad.b);
  ctx.lineTo(px(0), h - pad.b);
  ctx.closePath();
  ctx.fillStyle = grad;
  ctx.fill();

  ctx.beginPath();
  ctx.moveTo(px(0), py(points[0][1]));
  for (let i = 1; i < points.length; i++) ctx.lineTo(px(i), py(points[i][1]));
  ctx.strokeStyle = '#ffb02e';
  ctx.lineWidth = 2;
  ctx.lineJoin = 'round';
  ctx.stroke();

  const last = points[points.length - 1];
  ctx.beginPath();
  ctx.arc(px(points.length - 1), py(last[1]), 3.2, 0, Math.PI * 2);
  ctx.fillStyle = '#ffb02e';
  ctx.fill();

  ctx.fillStyle = '#5d6b7d';
  ctx.font = '10px "Cascadia Mono", monospace';
  ctx.textAlign = 'left';
  ctx.fillText(fmtShort(max), pad.l, pad.t - 4);
  ctx.fillText(fmtShort(min), pad.l, h - 5);
}

/* ------------------------------------------------------------------ overview */

function renderOverview(view) {
  view.innerHTML = `
    <div class="grid c4" id="ov-stats"></div>
    <div class="grid c2" style="margin-top:14px">
      <div class="card">
        <h2>电网存量走势</h2>
        <div class="chart-box" style="height:220px"><canvas id="ov-chart"></canvas></div>
        <div class="chart-legend">
          <span><i style="background:#ffb02e"></i>EU 存量</span>
          <span id="ov-chart-note" class="dim"></span>
        </div>
      </div>
      <div class="card">
        <h2>机器状态分布</h2>
        <div id="ov-status"></div>
        <h2 style="margin-top:18px">耗电排行</h2>
        <div id="ov-top"></div>
      </div>
    </div>
    <div class="card" style="margin-top:14px" id="ov-server-card">
      <h2>服务器状态 <span class="dim small" id="ov-server-note"></span></h2>
      <div id="ov-server"></div>
    </div>
    <div class="card" style="margin-top:14px" id="ov-alerts-card">
      <h2>告警 <span class="dim small" id="ov-alert-count"></span>
        <button class="btn sm" id="ov-alert-clear" style="float:right">清空</button></h2>
      <div id="ov-alerts"></div>
    </div>
    <div class="card" style="margin-top:14px">
      <h2>在线玩家</h2>
      <div id="ov-players"></div>
    </div>`;

  S.update = () => {
    const d = S.data;
    const net = d.network || {};
    const sum = d.summary || {};
    const eu = euText(net.eu);
    const cards = [
      { cls: 'amber', label: '总剩余电量', value: eu.short, unit: 'EU', hint: eu.exact + ' EU' },
      { cls: 'green', label: '瞬时变化', value: (net.eut >= 0 ? '+' : '') + fmtShort(net.eut), unit: 'EU/t', hint: '正=充能 负=放电' },
      { cls: 'blue', label: '窗口均值', value: net.hasAvg ? (net.avgEut >= 0 ? '+' : '') + fmtShort(net.avgEut) : '—', unit: 'EU/t', hint: net.windowName || '5 分钟窗口' },
      {
        cls: 'purple',
        label: '机器运行',
        value: `${sum.running || 0}/${sum.machines || 0}`,
        unit: '台',
        hint: `待机 ${sum.idle || 0} · 停机 ${sum.stopped || 0} · 未成型 ${sum.unformed || 0}`,
      },
    ];
    $('#ov-stats').innerHTML = cards
      .map(
        (c) => `<div class="card stat ${c.cls}"><div class="glow"></div>
        <div class="label">${c.label}</div>
        <div class="value">${c.value}<span class="unit">${c.unit}</span></div>
        <div class="hint">${esc(c.hint)}</div></div>`,
      )
      .join('');

    drawChart($('#ov-chart'), (net.points || []).map((p) => [p[0], p[1]]), { empty: '等待 GTSWN / 原生采样…' });
    $('#ov-chart-note').textContent = net.source === 'gtswn' ? '来源：GTSWN 采样' : '来源：GT 原生池（本机采样）';

    const rows = [
      ['running', '运行中', 'var(--green)'],
      ['idle', '待机', 'var(--amber)'],
      ['stopped', '已停机', 'var(--red)'],
      ['unformed', '结构未成型', 'var(--purple)'],
    ];
    const total = Math.max(1, sum.machines || 0);
    $('#ov-status').innerHTML = rows
      .map(
        ([k, label, color]) => `<div class="bar-row" style="grid-template-columns:76px 1fr 46px">
        <span>${label}</span>
        <span class="bar"><i style="width:${((sum[k] || 0) / total) * 100}%;background:${color}"></i></span>
        <span class="mono" style="text-align:right">${sum[k] || 0}</span></div>`,
      )
      .join('');

    const top = (d.machines || [])
      .filter((m) => m.euT > 0)
      .sort((a, b) => b.euT - a.euT)
      .slice(0, 5);
    $('#ov-top').innerHTML = top.length
      ? `<table><tbody>${top
          .map(
            (m) => `<tr><td class="ellipsis" title="${esc(m.name)}">${esc(m.name)}</td>
            <td class="num">${fmtInt(m.euT)} EU/t</td></tr>`,
          )
          .join('')}</tbody></table>`
      : `<div class="dim small" style="padding:6px 0">还没有正在耗电的机器</div>`;

    const players = d.players || [];
    $('#ov-players').innerHTML = players.length
      ? `<div class="grid c3">${players
          .map(
            (p) => `<div class="card" style="padding:12px">
          <div class="player-head"><div class="avatar">${esc(p.name.slice(0, 2).toUpperCase())}</div>
          <div class="who"><b>${esc(p.name)}</b><span>${esc(p.gamemode)} · DIM ${p.dim}</span></div></div></div>`,
          )
          .join('')}</div>`
      : `<div class="empty-state">暂无玩家在线</div>`;
  };
}

/* ------------------------------------------------------------------ grid */

function renderGrid(view) {
  view.innerHTML = `
    <div class="grid c3" id="gd-stats"></div>
    <div class="card" style="margin-top:14px">
      <div class="toolbar" style="margin-bottom:10px">
        <h2 style="margin:0">电网历史</h2>
        <span class="spacer grow"></span>
        <div class="seg" id="gd-windows">
          ${WINDOWS.map((w, i) => `<button data-w="${i}" class="${i === S.window ? 'active' : ''}">${w}</button>`).join('')}
        </div>
        <button class="btn sm" id="gd-activate">唤醒采样</button>
      </div>
      <div class="chart-box"><canvas id="gd-chart"></canvas></div>
      <div class="chart-legend"><span><i style="background:#ffb02e"></i>EU 存量</span><span id="gd-note" class="dim"></span></div>
    </div>
    <div class="card" style="margin-top:14px">
      <h2>网络详情</h2>
      <div id="gd-detail"></div>
    </div>`;

  $$('#gd-windows button').forEach((b) =>
    b.addEventListener('click', () => {
      S.window = Number(b.dataset.w);
      $$('#gd-windows button').forEach((x) => x.classList.toggle('active', x === b));
      loadWindow();
    }),
  );
  $('#gd-activate').addEventListener('click', async () => {
    try {
      const r = await api('/api/network/activate', { method: 'POST' });
      toast(r.ok ? '已唤醒 GTSWN 采样' : 'GTSWN 未安装或未启用', r.ok ? 'ok' : 'err');
    } catch (e) {
      toast('操作失败：' + (e.code === 401 ? '令牌无效' : e.message), 'err');
    }
  });

  S.update = () => {
    const net = (S.net && S.net.window === S.window ? S.net : null) || S.data.network || {};    const eu = euText(net.eu);
    const cards = [
      { cls: 'amber', label: '总剩余电量', value: eu.short, unit: 'EU', hint: eu.exact },
      { cls: 'green', label: '瞬时变化率', value: (net.eut >= 0 ? '+' : '') + fmtShort(net.eut), unit: 'EU/t', hint: '最近两个采样点斜率' },
      {
        cls: 'blue',
        label: '窗口平均',
        value: net.hasAvg ? (net.avgEut >= 0 ? '+' : '') + fmtShort(net.avgEut) : '—',
        unit: 'EU/t',
        hint: '窗口：' + (WINDOWS[net.window || 0] || '5 分钟'),
      },
    ];
    $('#gd-stats').innerHTML = cards
      .map(
        (c) => `<div class="card stat ${c.cls}"><div class="glow"></div>
      <div class="label">${c.label}</div>
      <div class="value">${c.value}<span class="unit">${c.unit}</span></div>
      <div class="hint ellipsis" title="${esc(c.hint)}">${esc(c.hint)}</div></div>`,
      )
      .join('');

    drawChart($('#gd-chart'), (net.points || []).map((p) => [p[0], p[1]]), { empty: '该窗口暂无采样点' });
    const pts = (net.points || []).length;
    $('#gd-note').textContent = `来源：${net.source === 'gtswn' ? 'GTSWN' : 'GT 原生池'} · ${pts} 个采样点`;

    const detail = [
      ['账户 owners', net.ownerName || net.owner || '—'],
      ['数据源', net.source === 'gtswn' ? 'GTSWN 监控数据集' : 'GT WirelessNetworkManager'],
      ['采样活跃', net.source === 'gtswn' ? (net.online ? '是' : '否（超时未采样）') : '—'],
      ['最近采样 tick', net.sampleTick || '—'],
      ['传输节奏', `${net.ticksBetweenTransfer || 2000} tick · ${net.energyAdditions || 4} 次缓冲`],
    ];
    $('#gd-detail').innerHTML = `<dl class="kv">${detail
      .map(([k, v]) => `<dt>${esc(k)}</dt><dd>${esc(v)}</dd>`)
      .join('')}</dl>`;
  };

  if (S.window !== 0) loadWindow();
}

async function loadWindow() {
  try {
    const data = await api('/api/network?window=' + S.window);
    S.net = data;
    if (S.page === 'grid' && S.update) S.update();
  } catch (e) {
    toast('读取窗口失败：' + e.message, 'err');
  }
}

/* ------------------------------------------------------------------ machines */

function tierClass(tier) {
  return 't' + Math.max(0, Math.min(14, Number(tier) || 0));
}

function machineIcon(m) {
  const t = Math.max(0, Math.min(14, Number(m.tier) || 0));
  const q = `machine=${encodeURIComponent(m.iconKey || '')}&item=${encodeURIComponent(
    m.iconItem || '',
  )}&meta=${Number(m.iconMeta) || 0}&name=${encodeURIComponent(m.iconName || m.name || '')}&zh=${encodeURIComponent(m.nameZh || '')}&mod=${encodeURIComponent(m.mod || '')}&mk=${encodeURIComponent(m.kind || 'single')}`;
  const iso = m.iconItem ? `/api/icon?${q}&iso=1&tier=${t}&tn=${encodeURIComponent(m.tierName || '')}` : '';
  const side = m.iconItem && m.iconKey ? `/api/icon?${q}&kind=side&tier=${t}` : '';
  return `<div class="m-icon ${tierClass(t)}${iso ? '' : ' noimg'}" title="${esc(m.tierName || '')}">
      <svg class="m-fallback" viewBox="0 0 56 56" aria-hidden="true">
        <polygon class="f-top" points="28,4 52,18 28,32 4,18"></polygon>
        <polygon class="f-left" points="4,18 28,32 28,56 4,42"></polygon>
        <polygon class="f-right" points="52,18 28,32 28,56 52,42"></polygon>
      </svg>
      ${
        side
          ? `<img class="m-face top" alt="" src="${side}"><img class="m-face left" alt="" src="${side}"><img class="m-face right" alt="" src="${side}">`
          : ''
      }
      ${iso ? `<img class="m-iso" alt="" loading="lazy" src="${iso}">` : ''}
      <span class="m-tier">${esc(m.tierName || '?')}</span>
    </div>`;
}

function machineCard(m) {
  const st = STATUS[m.status] || STATUS.idle;
  const remain = Math.max(0, (m.total || 0) - (m.progress || 0));
  const p = pct(m.progress, m.total);
  const running = m.status === 'running';
  const euT = m.euT ? fmtInt(m.euT) : '0';
  const recipe = m.recipe || m.output || m.info?.[0] || '—';
  return `<div class="card m-card" data-id="${m.id}">
    <div class="m-head">
      ${machineIcon(m)}
      <div class="m-title">
        <div class="m-name" data-open="${esc(m.id || '')}" title="${esc(m.name)}">${esc(m.nameZh || m.name)}</div>
        <div class="m-sub">${(m.category || 'electric') === 'steam' ? '蒸汽' : '电力'} ·
          ${m.kind === 'multi' ? '多方块' : '单方块'} · ${esc(m.ownerName || '-')} ·
          DIM ${m.dim} · ${m.x}, ${m.y}, ${m.z}</div>
      </div>
      <div class="m-actions">
        <span class="chip ${st.cls}">${st.label}</span>
        <button class="btn sm ${running ? 'danger' : 'primary'}" data-act="${running ? 'stop' : 'start'}"
          ${m.status === 'unformed' ? 'disabled' : ''}>${running ? '关闭' : '启动'}</button>
      </div>
    </div>

    <div class="m-progress">
      <div class="progress ${running ? 'run' : 'stop'}"><i style="width:${p.toFixed(1)}%"></i></div>
      <div class="m-progress-meta">
        <span class="mono">${p.toFixed(0)}%</span>
        <span>剩余 <b class="mono" data-remain="${remain}" data-gen="${S.data.generatedAt}">${fmtTicks(remain)}</b></span>
        <span class="dim">${fmtInt(m.progress)} / ${fmtInt(m.total)} tick</span>
      </div>
    </div>

    <div class="m-metrics">
      <div><span class="mk">耗电</span><b class="mono">${euT}</b> EU/t</div>
      <div><span class="mk">电压</span><b class="mono">${esc(m.tierName || '?')}</b> · ${fmtInt(m.amps || 0)}A</div>
      <div><span class="mk">缓存</span><b class="mono">${fmtShort(m.buffer)}</b> / ${fmtShort(m.capacity)} EU</div>
      <div><span class="mk">等级</span>${esc(m.voltage ? fmtInt(m.voltage) + ' V' : '—')}</div>
    </div>

    <div class="m-recipe" title="${esc(recipe)}">
    <button class="m-group-btn" data-group-for="${esc(m.id)}">${groupOf(m.id) ? "分组：" + esc(groupOf(m.id)) : "+ 分组"}</button>
    <button class="m-note-btn" data-note-for="${esc(m.id)}">${metaEntry(m.id).note ? "备注：" + esc(metaEntry(m.id).note) : "+ 备注"}</button>
      <span class="mk">${running ? '正在进行' : '状态'}</span>${esc(m.shutdown && !running ? shutdownText(m) : recipe)}
    </div>
  </div>`;
}

function renderMachines(view) {
  if (S.sub === "groups") { renderGroupsPage(view); return; }
  const cards = S.view !== 'table';
  view.innerHTML = `
    ${subTabs()}
    <div class="toolbar">
      <input type="text" id="mc-search" placeholder="搜索机器名 / 坐标 / 所有者" value="${esc(S.query)}" style="width:240px">
      <div class="seg" id="mc-cat">
        ${[
          ['all', '全部'],
          ['steam', '蒸汽'],
          ['electric', '电力'],
        ]
          .map(([k, l]) => `<button data-c="${k}" class="${S.cat === k ? 'active' : ''}">${l}</button>`)
          .join('')}
      </div>
      <div class="seg" id="mc-filter">
        ${[
          ['all', '全部'],
          ['running', '运行中'],
          ['idle', '待机'],
          ['stopped', '已停机'],
          ['unformed', '未成型'],
        ]
          .map(([k, l]) => `<button data-f="${k}" class="${S.filter === k ? 'active' : ''}">${l}</button>`)
          .join('')}
      </div>
      <select id="mc-dim"></select>
      <span class="spacer grow"></span>
      <div class="seg" id="mc-view">
        <button data-v="cards" class="${cards ? 'active' : ''}">卡片</button>
        <button data-v="table" class="${cards ? '' : 'active'}">表格</button>
      </div>
      <button class="btn sm" id="mc-start-all">全部启动</button>
      <button class="btn sm danger" id="mc-stop-all">全部停止</button>
    </div>
    <div id="mc-list"></div>
    <div class="dim small" style="margin-top:10px" id="mc-count"></div>`;

  $('#mc-search').addEventListener('input', (e) => {
    S.query = e.target.value;
    updateMachines();
  });
  $$('#mc-cat button').forEach((b) =>
    b.addEventListener('click', () => {
      S.animNext = true;
      S.cat = b.dataset.c;
      $$('#mc-cat button').forEach((x) => x.classList.toggle('active', x === b));
      updateMachines();
    }),
  );
  $$('#mc-filter button').forEach((b) =>
    b.addEventListener('click', () => {
      S.animNext = true;
      S.filter = b.dataset.f;
      $$('#mc-filter button').forEach((x) => x.classList.toggle('active', x === b));
      updateMachines();
    }),
  );
  $('#mc-dim').addEventListener('change', (e) => {
      S.animNext = true;
    S.dim = e.target.value;
    updateMachines();
  });
  $$('#mc-view button').forEach((b) =>
    b.addEventListener('click', () => {
      S.animNext = true;
      S.view = b.dataset.v;
      localStorage.setItem('gtnhdash.view', S.view);
      $$('#mc-view button').forEach((x) => x.classList.toggle('active', x === b));
      updateMachines();
    }),
  );
  $('#mc-start-all').addEventListener('click', () => batchControl('start'));
  $('#mc-stop-all').addEventListener('click', () => batchControl('stop'));

  S.update = () => {
    const dims = (S.data.dims || []).slice();
    const sel = $('#mc-dim');
    const wanted = S.dim;
    sel.innerHTML =
      `<option value="all">全部维度</option>` +
      dims
        .map((d) => `<option value="${d.dim}" ${String(d.dim) === String(wanted) ? 'selected' : ''}>${esc(d.name)} (DIM ${d.dim})</option>`)
        .join('');
    updateMachines();
  };
}

function filteredMachines() {
  const metaMap = (S.data.meta && S.data.meta.meta) || {};
  return (S.data.machines || []).filter((m) => {
    const g = (metaMap[m.id] && metaMap[m.id].group) || "";
    if (S.group === "__none__") { if (g) return false; }
    else if (S.group && g !== S.group) return false;
    if (S.cat !== 'all' && (m.category || 'electric') !== S.cat) return false;
    if (S.filter !== 'all' && m.status !== S.filter) return false;
    if (S.dim !== 'all' && String(m.dim) !== String(S.dim)) return false;
    if (!S.query) return true;
    const q = S.query.toLowerCase();
    return (
      (m.name || '').toLowerCase().includes(q) ||
      (m.nameZh || '').toLowerCase().includes(q) ||
      m.id.includes(q) ||
      (m.ownerName || '').toLowerCase().includes(q)
    );
  }).sort(byName);
}

/** Default order: A-Z by display name, identical machines stay together. */
function byName(a, b) {
  const an = (a.nameZh || a.name || '').toString();
  const bn = (b.nameZh || b.name || '').toString();
  return (
    an.localeCompare(bn, 'zh') ||
    (a.dim - b.dim) ||
    (a.x - b.x) ||
    (a.z - b.z)
  );
}

function updateMachines() {
  const host = $('#mc-list');
  if (!host) return;
  const list = filteredMachines();
  const cards = S.view !== 'table';
  if (!list.length) {
    host.innerHTML = `<div class="empty-state"><b>没有匹配的机器</b>已加载区块中未找到 GT 机器，或筛选条件过严。</div>`;
  } else if (cards) {
    host.innerHTML = `<div class="m-cards">${list.map(machineCard).join('')}</div>`;
  } else {
    host.innerHTML = `<div class="table-wrap"><table>
      <thead><tr>
        <th>机器</th><th>状态</th><th>进度</th><th class="num">剩余</th><th class="num">EU/t</th>
        <th class="num">缓存</th><th>位置</th><th class="num">操作</th>
      </tr></thead>
      <tbody>${list.map(machineRow).join('')}</tbody></table></div>`;
  }
  $('#mc-count').textContent = `显示 ${list.length} / 共 ${(S.data.machines || []).length} 台 · 数据每 ${
    S.data.server.scanIntervalTicks
  } tick 刷新`;
  if (S.animNext) {
    const box = host.querySelector(".m-cards, .table-wrap");
    if (box) box.classList.add("anim");
    S.animNext = false;
  }

  $$('#mc-list button[data-act]').forEach((btn) =>
    btn.addEventListener('click', async () => {
      const row = btn.closest('[data-id]');
      const id = row.dataset.id;
      btn.disabled = true;
      const label = btn.textContent;
      btn.textContent = '…';
      try {
        const r = await api('/api/machines/control', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ ids: [id], action: btn.dataset.act }),
        });
        if (r.error) toast('控制被拒绝：' + r.error, 'err');
        else toast(r.ok === 1 ? '指令已执行' : (r.results && r.results[0] ? r.results[0].message : '未生效'), r.ok === 1 ? 'ok' : 'err');
      } catch (e) {
        toast('控制失败：' + (e.code === 401 ? '登录已过期' : e.code === 404 ? '接口不可用' : e.message), 'err');
      }
      btn.textContent = label;
      refresh(true);
    }),
  );
}

function machineRow(m) {
  const st = STATUS[m.status] || STATUS.idle;
  const remain = Math.max(0, (m.total || 0) - (m.progress || 0));
  const p = pct(m.progress, m.total);
  const running = m.status === 'running';
  return `<tr data-id="${m.id}">
    <td>
      <div class="ellipsis" title="${esc(m.name)}">${esc(m.nameZh || m.name)}</div>
      <div class="dim small">${m.kind === 'multi' ? '多方块' : '单方块'}${m.output ? ' · ' + esc(m.output) : ''}</div>
    </td>
    <td><span class="chip ${st.cls}">${st.label}</span>${
      m.shutdown
        ? `<div class="dim small ellipsis" title="${esc(shutdownText(m))}">${esc(shutdownText(m))}</div>`
        : ''
    }</td>
    <td style="min-width:150px">
      <div class="progress ${running ? 'run' : 'stop'}"><i style="width:${p.toFixed(1)}%"></i></div>
      <div class="dim small" style="margin-top:3px">${p.toFixed(0)}% · ${fmtInt(m.progress)}/${fmtInt(m.total)} tick</div>
    </td>
    <td class="num" data-remain="${remain}" data-gen="${S.data.generatedAt}">${fmtTicks(remain)}</td>
    <td class="num">${m.euT ? fmtInt(m.euT) : '0'}</td>
    <td class="num" title="${fmtInt(m.buffer)} / ${fmtInt(m.capacity)} EU">${fmtShort(m.buffer)}</td>
    <td class="mono dim small">DIM ${m.dim} · ${m.x}, ${m.y}, ${m.z}</td>
    <td class="num">
      <button class="btn sm ${running ? 'danger' : 'primary'}" data-act="${running ? 'stop' : 'start'}"
        ${m.status === 'unformed' ? 'disabled' : ''}>${running ? '停止' : '启动'}</button>
    </td>
  </tr>`;
}
function playerCard(p) {
  const hp = pct(p.health, p.maxHealth || 20);
  return `<div class="card player-card">
    <div class="player-head">
      <div class="avatar-wrap">
        <div class="avatar">${esc(p.name.slice(0, 2).toUpperCase())}</div>
        <img class="avatar-img" alt="" loading="lazy" data-name="${esc(p.name)}" data-uuid="${esc(p.uuid)}"
          src="https://mc-heads.net/avatar/${encodeURIComponent(p.name)}/64">
      </div>
      <div class="who"><b>${esc(p.name)}</b><span>${esc(p.gamemode)} · DIM ${p.dim}${
        p.op ? ' · OP' : ''
      }</span></div>
      <span class="spacer" style="flex:1"></span>
      <span class="chip ${p.flying ? 'idle' : ''}">${p.flying ? '飞行中' : '地面'}</span>
    </div>
    <div class="bars">
      <div class="bar-row"><span>生命</span><span class="bar hp"><i style="width:${hp}%"></i></span><span class="mono">${p.health}/${p.maxHealth}</span></div>
      <div class="bar-row"><span>饱食</span><span class="bar food"><i style="width:${(p.food / 20) * 100}%"></i></span><span class="mono">${p.food}/20</span></div>
      <div class="bar-row"><span>护甲</span><span class="bar armor"><i style="width:${Math.min(100, (p.armor / 20) * 100)}%"></i></span><span class="mono">${p.armor}</span></div>
    </div>
    <div class="dim small mono">${p.x.toFixed(1)}, ${p.y.toFixed(1)}, ${p.z.toFixed(1)}</div>
    
  </div>`;
}

function renderPlayers(view) {
  view.innerHTML = `<div class="grid c3" id="pl-grid"></div>`;
  S.update = () => {
    const players = S.data.players || [];
    const _plSig = JSON.stringify(players);
    if (S._plSig === _plSig) return;
    S._plSig = _plSig;
    $('#pl-grid').innerHTML = players.length
      ? players.map(playerCard).join('')
      : `<div class="empty-state" style="grid-column:1/-1"><b>暂无玩家在线</b>玩家加入后这里会显示生命、饱食、护甲与坐标。</div>`;
  };
}

/* ------------------------------------------------------------------ inventory */

function slotCell(item, hot) {
  if (!item || item.id == null) return `<div class="slot empty ${hot ? 'hot' : ''}"></div>`;
  const dmg = item.maxDamage > 0 ? pct(item.maxDamage - item.damage, item.maxDamage) : null;
  return `<div class="slot filled ${hot ? 'hot' : ''}" title="${esc(item.name)} · ${esc(item.id)}">
    <img class="item-ico" alt="" loading="lazy"
      src="/api/icon?item=${encodeURIComponent(item.id)}&meta=${Number(item.damage) || 0}">
    <div class="nm">${esc(item.name.length > 16 ? item.name.slice(0, 15) + '…' : item.name)}</div>
    ${item.count > 1 ? `<span class="cnt">${item.count}</span>` : ''}
    ${dmg != null ? `<span class="dmg"><i style="width:${dmg}%"></i></span>` : ''}
  </div>`;
}

function renderInventory(view) {
  view.innerHTML = `
    <div class="toolbar"><div class="seg" id="inv-tabs"></div><span class="spacer grow"></span>
      <span class="dim small" id="inv-note"></span></div>
    <div id="inv-body"></div>`;

  S.update = () => {
    const players = S.data.players || [];
    if (!players.length) {
      $('#inv-body').innerHTML = `<div class="empty-state"><b>暂无玩家在线</b>背包只能在玩家在线时读取。</div>`;
      $('#inv-tabs').innerHTML = '';
      return;
    }
    if (!S.inv || !players.some((p) => p.uuid === S.inv)) S.inv = players[0].uuid;
    const _tabsSig = players.map((p) => p.uuid + p.name).join('|');
    if (S._invTabsSig !== _tabsSig) {
      S._invTabsSig = _tabsSig;
      $('#inv-tabs').innerHTML = players
      .map(
        (p) =>
          `<button data-u="${esc(p.uuid)}" class="${p.uuid === S.inv ? 'active' : ''}">${esc(p.name)}</button>`,
      )
      .join('');
      $$('#inv-tabs button').forEach((b) =>
      b.addEventListener('click', () => {
        S.inv = b.dataset.u;
        S.update();
      }),
      );
    }

    const p = players.find((x) => x.uuid === S.inv);
    const inv = (p && p.inventory) || { main: [], armor: [], selected: 0 };
    const main = inv.main || [];
    const hotbar = main.slice(27, 36);
    const row27 = main.slice(0, 27);
    const armor = inv.armor || [];
    $('#inv-note').textContent = `主背包 36 格 · 护甲 4 格${p ? ' · ' + esc(p.name) : ''}`;
    $('#inv-body').innerHTML = `
      <div class="card">
        <div class="slot-tag">护甲</div>
        <div class="slot-grid">${[0, 1, 2, 3].map((i) => slotCell(armor[i], false)).join('')}</div>
        <div class="slot-tag">主背包</div>
        <div class="slot-grid" style="grid-template-columns:repeat(9,52px)">
          ${row27.map((it) => slotCell(it, false)).join('')}
        </div>
        <div class="slot-tag">快捷栏</div>
        <div class="slot-grid" style="grid-template-columns:repeat(9,52px)">
          ${hotbar.map((it, i) => slotCell(it, i === inv.selected)).join('')}
        </div>
      </div>`;
  };
}

/* ------------------------------------------------------------------ settings */

function modulesCard() {
  return `<div class="card" id="modules-card">
    <h2>模块</h2>
    <div class="dim small" id="modules-folder">读取中…</div>
    <div id="modules-list" style="margin-top:10px"></div>
    <button class="btn sm" id="modules-reload" style="margin-top:10px">重新加载全部</button>
  </div>`;
}

function loadModules() {
  const list = document.getElementById('modules-list');
  if (!list) return;
  api('/api/modules').then((d) => {
    const folder = document.getElementById('modules-folder');
    if (folder) folder.textContent = d.folder ? '目录：' + d.folder : '';
    const mods = d.modules || [];
    list.innerHTML = mods.length
      ? `<div class="table-wrap"><table><thead><tr><th>模块</th><th>文件</th><th>状态</th><th></th></tr></thead><tbody>${mods
          .map(
            (m) => `<tr>
              <td>${esc(m.name || m.id || m.jar)}</td>
              <td class="dim small">${esc(m.jar)}</td>
              <td>${m.ok ? esc(m.status || '已加载') : '<span class="chip bad">' + esc(m.error || '加载失败') + '</span>'}</td>
              <td><button class="btn sm" data-mod-reload="${esc(m.jar)}">重载</button></td>
            </tr>`,
          )
          .join('')}</tbody></table></div>`
      : '<div class="dim small">还没有模块。把 jar 放进上面那个目录即可。</div>';
    $$('#modules-list [data-mod-reload]').forEach((b) =>
      b.addEventListener('click', () => {
        api('/api/modules/reload?jar=' + encodeURIComponent(b.dataset.modReload), { method: 'POST' }).then(loadModules);
      }),
    );
  });
}

function renderSettings(view) {
  const s = S.session || {};
  const viaText = { ip: '受信任 IP（免登录）', cookie: '浏览器 Cookie 会话', token: '令牌', password: '密码登录', none: '未登录' };
  view.innerHTML = `
    <div class="grid c2">
      ${uiCard(s)}
      ${modulesCard()}
      <div class="card">
        <h2>登录与连接</h2>
        <dl class="kv">
          <dt>当前身份</dt><dd>${esc(viaText[s.via] || s.via || '-')}</dd>
          <dt>来源地址</dt><dd>${esc(s.remote || '-')}</dd>
          <dt>密码登录</dt><dd>${s.passwordConfigured ? '已配置' : '未配置（config: security.password）'}</dd>
          <dt>IP 白名单</dt><dd>${esc(s.allowIps || '未配置')}</dd>
          <dt>本机免登录</dt><dd>${s.allowLoopback ? '开启' : '关闭'}</dd>
        </dl>
        <div style="display:flex;gap:10px;margin-top:14px;flex-wrap:wrap">
          <label class="small muted" style="flex:1;min-width:180px">刷新间隔
            <select id="set-interval" style="width:100%;margin-top:6px">
              ${[1000, 2000, 3000, 5000, 10000]
                .map((v) => `<option value="${v}" ${S.interval === v ? 'selected' : ''}>${v / 1000} 秒</option>`)
                .join('')}
            </select>
          </label>
          <div style="display:flex;gap:8px;align-items:flex-end">
            <button class="btn primary" id="set-save">保存</button>
            <button class="btn danger" id="set-logout" ${s.via === 'cookie' ? '' : 'disabled'}>退出登录</button>
          </div>
        </div>
        <p class="dim small" style="margin:10px 0 0">
          页面不再保存任何令牌；登录态只存在于服务端签发的 HttpOnly Cookie（${Math.round(
            (720 * 60) / 3600,
          )} 小时内有效，可在配置的 security.sessionMinutes 调整）。
        </p>
        <div style="display:flex;gap:8px;align-items:center;margin-top:12px;flex-wrap:wrap">
          <button class="btn sm" id="set-sound">跳电音效：${soundEnabled() ? '开' : '关'}</button>
          <button class="btn sm" id="set-test-sound">试听</button>
          <button class="btn sm" id="set-test-alert">模拟一条跳电</button>
          <span class="dim small">跳电/断电停机时响三声下行警报</span>
        </div>
      </div>
      <div class="card">
        <h2>服务端状态</h2>
        <dl class="kv">
          <dt>地址</dt><dd>${esc(location.origin)}</dd>
          <dt>模组版本</dt><dd>${esc(S.data ? S.data.server.modVersion : '-')}</dd>
          <dt>GTSWN</dt><dd>${S.data && S.data.server.gtswn ? '已安装 ' + esc(S.data.server.gtswnVersion) : '未安装（使用 GT 原生数据）'}</dd>
          <dt>控制权限</dt><dd>${S.data && S.data.server.allowControl ? '已开启' : '只读（配置允许后可启停）'}</dd>
          <dt>背包读取</dt><dd>${S.data && S.data.server.exposeInventories ? '已开启' : '已关闭'}</dd>
          <dt>扫描周期</dt><dd>${S.data ? S.data.server.scanIntervalTicks + ' tick' : '-'}</dd>
        </dl>
      </div>
    </div>
    <div class="card" style="margin-top:14px">
      <h2>三种进入方式</h2>
      <details class="help" open>
        <summary>1. 本机 / 白名单 IP 直接打开</summary>
        <p>默认 <code class="inline">security.allowLoopback=true</code>，本机浏览器不需要登录。局域网可把网段写进
        <code class="inline">security.allowIps</code>（如 <code class="inline">192.168.1.0/24</code>），这些地址同样免登录。</p>
      </details>
      <details class="help" style="margin-top:8px">
        <summary>2. 一次性链接</summary>
        <p>打开 <code class="inline">http://地址:端口/?token=&lt;令牌&gt;</code>，服务端会写入 Cookie 并 302 到干净的地址，
        地址栏里不会留下令牌，也不需要手动输入任何东西。令牌见 <code class="inline">config/gtnhdash.cfg</code> 或
        <code class="inline">/gtnhdash token</code>。</p>
      </details>
      <details class="help" style="margin-top:8px">
        <summary>3. 密码登录</summary>
        <p>在 <code class="inline">config/gtnhdash.cfg</code> 设置 <code class="inline">security.password</code> 后重启，
        面板会显示密码框；登录成功后同样是 HttpOnly Cookie，不回传密码、不在前端保存凭据。</p>
      </details>
    </div>`;

  $('#set-save').addEventListener('click', () => {
    S.interval = Number($('#set-interval').value);
    localStorage.setItem('gtnhdash.interval', String(S.interval));
    toast('已保存', 'ok');
    refresh(true);
  });
  bindUiCard(view);
  $('#set-sound').addEventListener('click', () => {
    S.sound = !soundEnabled();
    localStorage.setItem('gtnhdash.sound', S.sound ? '1' : '0');
    $('#set-sound').textContent = '跳电音效：' + (S.sound ? '开' : '关');
    if (S.sound) ensureAudio();
  });
  $('#set-test-sound').addEventListener('click', () => {
    ensureAudio();
    playAlarm();
    toast('如果没声音，先点一下页面再试（浏览器要求先交互）', 'ok');
  });
  $('#set-test-alert').addEventListener('click', async () => {
    ensureAudio();
    try {
      await api('/api/alerts/test', { method: 'POST' });
      toast('已注入一条测试告警，下个刷新周期会响铃', 'ok');
    } catch (e) {
      toast('注入失败：' + (e.code === 401 ? '登录已过期' : e.message), 'err');
    }
  });
  $('#set-logout').addEventListener('click', async () => {    try {
      await api('/api/logout', { method: 'POST' });
    } catch (e) {
      /* logout is best effort */
    }
    await loadSession();
    toast('已退出登录');
    renderPage();
  });
  loadModules();
}

/* ------------------------------------------------------------------ boot */

function tickCountdowns() {
  const now = Date.now();
  $$('[data-remain]').forEach((td) => {
    const base = Number(td.dataset.remain) || 0;
    const gen = Number(td.dataset.gen) || now;
    const elapsedTicks = ((now - gen) / 1000) * 20;
    td.textContent = fmtTicks(Math.max(0, base - elapsedTicks));
  });
}

function boot() {
  if (!location.hash) location.hash = '#/overview';
  window.addEventListener('hashchange', route);
  $('#btn-refresh').addEventListener('click', () => refresh(true));
  // Browsers keep AudioContext suspended until the user interacts with the page.
  ['pointerdown', 'keydown', 'touchstart'].forEach((ev) =>
    window.addEventListener(ev, () => ensureAudio(), { once: true, passive: true }),
  );
  // Missing item icons / avatars fall back to the text placeholders already in the DOM.
  document.addEventListener(
    'load',
    (e) => {
      const t = e.target;
      if (!t || t.tagName !== 'IMG') return;
      if (t.classList.contains('m-face') && t.parentElement) t.parentElement.classList.add('faced');
      if (t.classList.contains('m-front') && t.parentElement) t.parentElement.classList.add('loaded');
    },
    true,
  );
  document.addEventListener(
    'error',
    (e) => {
      const t = e.target;
      if (!t || t.tagName !== 'IMG') return;
      if (t.classList.contains('m-front')) {
        if (t.parentElement) t.parentElement.classList.add('noimg');
        t.remove();
        return;
      }
      if (t.classList.contains('m-face')) {
        t.remove();
        return;
      }
      if (t.classList.contains('avatar-img')) {
        // Skin CDNs are frequently blocked in CN networks: try a couple before falling back to initials.
        const step = Number(t.dataset.step || 0);
        const name = t.dataset.name || '';
        const uuid = t.dataset.uuid || '';
        const urls = [
          `https://minotar.net/helm/${encodeURIComponent(name)}/64`,
          `https://crafatar.com/avatars/${encodeURIComponent(uuid)}?size=64&overlay`,
        ];
        if (step < urls.length) {
          t.dataset.step = String(step + 1);
          t.src = urls[step];
        } else {
          t.remove();
        }
        return;
      }
      if (t.classList.contains('item-ico') && t.parentElement) t.parentElement.classList.add('noicon');
      t.remove();
    },
    true,
  );
  loadSession().then(() => {
    route();
    refresh(true);
  });
  setInterval(() => {
    if (!document.hidden) refresh();
  }, Math.max(1000, S.interval));
  setInterval(tickCountdowns, 1000);
  window.addEventListener('resize', () => {
    if (S.update) S.update();
  if (S.page.indexOf('ext:') !== 0) view.classList.add('page-enter');
  });
  loadUi();
  bindUiDelegated();
}

boot();

/* ---------------------------------------------------------------- UI customisation (server side) */

const UI_THEME_NAMES = { dark: '深邃黑', light: '科技白', midnight: '午夜蓝', forest: '苔原绿' };

function applyUi(ui) {
  const root = document.documentElement;
  root.dataset.theme = ui.theme || 'dark';
  const accent = ui.accent || '#ffb02e';
  root.style.setProperty('--amber', accent);
  root.style.setProperty('--accent', accent);
  root.style.setProperty('--accent-soft', hexToRgba(accent, 0.16));
  root.style.setProperty('--accent-line', hexToRgba(accent, 0.38));
  root.style.setProperty('--bg-image', ui.background ? `url(${ui.background})` : 'none');
  root.style.setProperty('--bg-opacity', String(ui.bgOpacity ?? 0));
  root.style.setProperty('--bg-blur', `${ui.bgBlur ?? 0}px`);
  root.style.setProperty('--bg-dim', String(ui.bgDim ?? 0.55));
  document.body.classList.toggle('has-bg', !!ui.background);
  document.documentElement.dataset.motion = ui.motion === false ? 'off' : 'on';
}

function hexToRgba(hex, a) {
  const v = (hex || '#ffb02e').replace('#', '');
  const n = parseInt(v.length === 3 ? v.split('').map((c) => c + c).join('') : v, 16);
  return `rgba(${(n >> 16) & 255}, ${(n >> 8) & 255}, ${n & 255}, ${a})`;
}

async function loadUi() {
  try {
    const ui = await api('/api/ui');
    S.ui = Object.assign({}, S.ui || {}, ui);
    applyUi(S.ui);
  } catch (e) {
    applyUi(S.ui || {});
  }
}

async function saveUi(patch) {
  S.ui = Object.assign({}, S.ui, patch);
  applyUi(S.ui);
  const body = new URLSearchParams();
  Object.keys(S.ui).forEach((k) => {
    if (['theme', 'accent', 'bgOpacity', 'bgBlur', 'bgDim'].includes(k)) body.set(k, S.ui[k]);
    if (k === 'motion') body.set(k, S.ui.motion === false ? '0' : '1');
  });
  try {
    const ui = await api('/api/ui', { method: 'POST', body });
    S.ui = Object.assign(S.ui, ui);
    applyUi(S.ui);
  } catch (e) {
    console.warn('ui save failed', e);
  }
}

async function uploadBackground(file) {
  if (!file) return;
  const res = await fetch('/api/ui/background', {
    method: 'POST',
    credentials: 'same-origin',
    headers: { 'Content-Type': file.type || 'image/png', 'X-GTNH-Dash': '1' },
    body: file,
  });
  if (!res.ok) throw new Error('upload failed: ' + res.status);
  const ui = await res.json();
  S.ui = Object.assign(S.ui, ui);
  applyUi(S.ui);
}

async function clearBackground() {
  const ui = await api('/api/ui/background', { method: 'DELETE' });
  S.ui = Object.assign(S.ui, ui);
  applyUi(S.ui);
}

function uiCard(s) {
  const ui = S.ui || {};
  const themes = Object.keys(UI_THEME_NAMES);
  return `
      <div class="card ui-card">
        <h2>界面自定义 <span class="dim small">跟随服务器保存</span></h2>
        <div class="ui-themes">
          ${themes
            .map(
              (k) => `<button class="ui-theme ${ui.theme === k ? 'active' : ''}" data-theme="${k}">
                <span class="sw sw-${k}"></span>${UI_THEME_NAMES[k]}</button>`,
            )
            .join('')}
        </div>
        <div class="ui-row">
          <label class="small muted">强调色</label>
          <input type="color" id="ui-accent" value="${esc(ui.accent || '#ffb02e')}">
        </div>
        <div class="ui-row">
          <label class="small muted">背景图</label>
          <input type="file" id="ui-bg" accept="image/png,image/jpeg,image/webp">
          <button class="btn sm" id="ui-bg-clear">清除</button>
        </div>
        <div class="ui-row">
          <label class="small muted">背景透明度 <b id="ui-opacity-v">${Math.round((ui.bgOpacity ?? 0.35) * 100)}%</b></label>
          <input type="range" id="ui-opacity" min="0" max="100" value="${Math.round((ui.bgOpacity ?? 0.35) * 100)}">
        </div>
        <div class="ui-row">
          <label class="small muted">模糊 <b id="ui-blur-v">${Math.round(ui.bgBlur ?? 0)}px</b></label>
          <input type="range" id="ui-blur" min="0" max="30" value="${Math.round(ui.bgBlur ?? 0)}">
        </div>
        <div class="ui-row">
          <label class="small muted">压暗 <b id="ui-dim-v">${Math.round((ui.bgDim ?? 0.55) * 100)}%</b></label>
          <input type="range" id="ui-dim" min="0" max="100" value="${Math.round((ui.bgDim ?? 0.55) * 100)}">
        </div>
        </div>
        <div class="ui-row">
          <label class="small muted">界面动画</label>
          <button class="btn sm" id="ui-motion">${ui.motion === false ? '已关闭' : '开启'}</button>
          <span class="dim small">抽屉划入、选项卡淡入淡出</span>
        </div>
        <p class="dim small" style="margin:6px 0 0">主题、强调色和背景图存在服务器 config 目录，所有浏览器看到的一致。</p>
      </div>`;
}

function bindUiCard(view) {
  view.querySelectorAll('.ui-theme').forEach((b) =>
    b.addEventListener('click', () => {
      view.querySelectorAll('.ui-theme').forEach((x) => x.classList.toggle('active', x === b));
      saveUi({ theme: b.dataset.theme });
    }),
  );
  const accent = view.querySelector('#ui-accent');
  if (accent) accent.addEventListener('change', () => saveUi({ accent: accent.value }));
  const bg = view.querySelector('#ui-bg');
  if (bg) bg.addEventListener('change', () => uploadBackground(bg.files[0]).catch((e) => alert(e.message)));
  const clear = view.querySelector('#ui-bg-clear');
  if (clear) clear.addEventListener('click', () => clearBackground());
  const bindRange = (id, key, scale, label, suffix) => {
    const el = view.querySelector(id);
    const out = view.querySelector(label);
    if (!el) return;
    el.addEventListener('input', () => {
      if (out) out.textContent = Math.round(el.value) + suffix;
      applyUi(Object.assign({}, S.ui, { [key]: Number(el.value) / scale }));
    });
    el.addEventListener('change', () => saveUi({ [key]: Number(el.value) / scale }));
  };
  bindRange('#ui-opacity', 'bgOpacity', 100, '#ui-opacity-v', '%');
  bindRange('#ui-blur', 'bgBlur', 1, '#ui-blur-v', 'px');
  bindRange('#ui-dim', 'bgDim', 100, '#ui-dim-v', '%');
}

/* Delegated binding: works even if the settings view is re-rendered. */
function bindUiDelegated() {
  if (window.__uiDelegated) return;
  window.__uiDelegated = true;
  document.addEventListener('click', (e) => {
    const themeBtn = e.target.closest && e.target.closest('.ui-theme');
    if (themeBtn) {
      document.querySelectorAll('.ui-theme').forEach((x) => x.classList.toggle('active', x === themeBtn));
      saveUi({ theme: themeBtn.dataset.theme });
      return;
    }
    if (e.target.closest && e.target.closest('#ui-motion')) {
      saveUi({ motion: !(S.ui && S.ui.motion !== false) });
      var btn = document.getElementById('ui-motion');
      if (btn) btn.textContent = (S.ui && S.ui.motion !== false) ? '已关闭' : '开启';
      return;
    }
    if (e.target.closest && e.target.closest('#ov-alert-clear')) {
      api('/api/alerts', { method: 'POST' }).then(() => refresh(true)).catch(() => {});
      return;
    }
    if (e.target.closest && e.target.closest('#ui-bg-clear')) {
      clearBackground().catch(() => {});
    }
  });
  document.addEventListener('change', (e) => {
    if (e.target.id === 'ui-accent') saveUi({ accent: e.target.value });
    if (e.target.id === 'ui-bg' && e.target.files && e.target.files[0]) {
      uploadBackground(e.target.files[0]).catch((err) => alert(err.message));
    }
    if (['ui-opacity', 'ui-blur', 'ui-dim'].includes(e.target.id)) {
      const key = e.target.id === 'ui-opacity' ? 'bgOpacity' : e.target.id === 'ui-blur' ? 'bgBlur' : 'bgDim';
      const scale = e.target.id === 'ui-blur' ? 1 : 100;
      saveUi({ [key]: Number(e.target.value) / scale });
    }
  });
  document.addEventListener('input', (e) => {
    if (['ui-opacity', 'ui-blur', 'ui-dim'].includes(e.target.id)) {
      const key = e.target.id === 'ui-opacity' ? 'bgOpacity' : e.target.id === 'ui-blur' ? 'bgBlur' : 'bgDim';
      const scale = e.target.id === 'ui-blur' ? 1 : 100;
      const label = e.target.parentElement.querySelector('b');
      if (label) label.textContent = Math.round(e.target.value) + (key === 'bgBlur' ? 'px' : '%');
      applyUi(Object.assign({}, S.ui, { [key]: Number(e.target.value) / scale }));
    }
  });
}

/* ---------------------------------------------------------------- server card, alerts, runtime, drawer */

function fmtMB(v) { return v == null ? "-" : v + " MB"; }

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

async function openMachineDrawer(id) {
  if (!id) return;
  const existing = document.querySelector(".drawer");
  if (existing) existing.remove();
  const wrap = document.createElement("div");
  wrap.className = "drawer";
  wrap.dataset.machineId = id;
  wrap.innerHTML = `<div class="drawer-mask"></div><aside class="drawer-body">
      <div class="drawer-head"><b>机器详情</b><button class="btn sm" id="drawer-close">关闭</button></div>
      <div class="drawer-content dim">正在读取…</div></aside>`;
  document.body.appendChild(wrap);
  requestAnimationFrame(function () { wrap.classList.add("open"); });
  function closeDrawer() {
    wrap.classList.add("closing");
    setTimeout(function () { wrap.remove(); }, 220);
  }
  wrap.querySelector(".drawer-mask").addEventListener("click", closeDrawer);
  wrap.querySelector("#drawer-close").addEventListener("click", closeDrawer);
  const content = wrap.querySelector(".drawer-content");
  try {
    const d = await api("/api/machine?id=" + encodeURIComponent(id));
    if (d.error) { content.textContent = "读取失败：" + d.error; return; }
    const items = d.items || [];
    const fluids = d.fluids || [];
    content.classList.remove("dim");
    content.innerHTML = `
      <div class="kv-grid">
        <div><span>能量</span><b>${fmtShort(d.energy)} / ${fmtShort(d.capacity)} EU</b></div>
        <div><span>状态</span><b>${d.working ? "运行中" : "未运行"}</b></div>
        <div><span>允许工作</span><b>${d.allowed ? "是" : "否"}</b></div>
      </div>
      <h3>分组与备注</h3>
      <input id="drawer-group" class="drawer-input" placeholder="分组名，例如 蒸汽机 / 发电" value="${esc(metaEntry(id).group)}">
      <textarea id="drawer-note" class="drawer-input" rows="2" placeholder="备注，例如 只跑矿石">${esc(metaEntry(id).note)}</textarea>
      <button class="btn sm" id="drawer-save">保存分组与备注</button>
      <h3>物品（${items.length}）</h3>
      ${items.length ? `<div class="drawer-items">${items.map((it) => `
        <div class="drawer-item"><b>${esc(it.name)}</b><span class="dim">x${it.count}</span>
        <span class="dim small">slot ${it.slot}</span></div>`).join("")}</div>` : `<div class="dim small">无物品</div>`}
      <h3>流体（${fluids.length}）</h3>
      ${fluids.length ? `<div class="drawer-items">${fluids.map((t) => `
        <div class="drawer-item"><b>${esc(t.fluid || "?")}</b>
        <span class="dim">${fmtShort(t.amount)} / ${fmtShort(t.capacity)} L</span></div>`).join("")}</div>` : `<div class="dim small">无流体</div>`}`;
  } catch (e) {
    content.textContent = "读取失败：" + e.message;
  }
}

/* click on a machine name opens the drawer */
document.addEventListener("click", (e) => {
  const el = e.target.closest && e.target.closest("[data-open]");
  if (el) openMachineDrawer(el.getAttribute("data-open")).then(addHatchSection);
});

/* machine groups */
function groupOf(id) {
  const meta = (S.data && S.data.meta && S.data.meta.meta) || {};
  return (meta[id] && meta[id].group) || "";
}

function renderGroups() {
  const host = document.getElementById("mc-groups");
  if (!host) return;
  const groups = (S.data && S.data.meta && S.data.meta.groups) || [];
  const items = [["", "全部"], ["__none__", "未分组"]].concat(groups.map((g) => [g, g]));
  host.innerHTML =
    items
      .map((it) => `<button data-g="${esc(it[0])}" class="${(S.group || "") === it[0] ? "active" : ""}">${esc(it[1])}</button>`)
      .join("") +
    (S.group && S.group !== "__none__"
      ? `<button class="btn sm" id="mc-group-start">组内全开</button><button class="btn sm" id="mc-group-stop">组内全关</button>`
      : "");
  host.querySelectorAll("button[data-g]").forEach((b) =>
    b.addEventListener("click", () => {
      S.group = b.getAttribute("data-g");
      S.animNext = true;
      updateMachines();
    }),
  );
  const start = document.getElementById("mc-group-start");
  if (start) start.addEventListener("click", () => groupControl(true));
  const stop = document.getElementById("mc-group-stop");
  if (stop) stop.addEventListener("click", () => groupControl(false));
}

async function groupControl(run) {
  const ids = (S.data.machines || []).filter((m) => groupOf(m.id) === S.group).map((m) => m.id);
  if (!ids.length) return;
  await api("/api/machines/control", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ ids, action: run ? "start" : "stop" }),
  });
  toast((run ? "启动 " : "停止 ") + ids.length + " 台", "ok");
  refresh(true);
}

function metaEntry(id) {
  const meta = (S.data && S.data.meta && S.data.meta.meta) || {};
  return meta[id] || { group: "", note: "" };
}

/* save group/note from the drawer */
document.addEventListener("click", async function (e) {
  if (!e.target || !e.target.closest || !e.target.closest("#drawer-save")) return;
  var wrap = document.querySelector(".drawer");
  if (!wrap) return;
  var id = wrap.dataset.machineId || "";
  var group = document.getElementById("drawer-group").value || "";
  var note = document.getElementById("drawer-note").value || "";
  var body = new URLSearchParams();
  body.set("id", id);
  body.set("group", group);
  body.set("note", note);
  await api("/api/machines/meta", { method: "POST", body: body });
  toast("已保存分组与备注", "ok");
  refresh(true);
});

/* ---------------------------------------------------------------- machine groups page */

/* ---------------------------------------------------------------- machine groups page */

function allGroups() {
  return (S.data && S.data.meta && S.data.meta.groups) || [];
}

function renderGroupsPage(view) {
  const groups = allGroups();
  if (!S.group && groups.length) S.group = groups[0];
  view.innerHTML = `
    ${subTabs()}
    <div class="toolbar">
      <select id="grp-select" style="min-width:180px"></select>
      <span class="dim small" id="grp-count"></span>
      <span class="spacer grow"></span>
      <button class="btn sm" id="grp-rename">重命名</button>
      <button class="btn sm danger" id="grp-del">删除分组</button>
      <button class="btn sm" id="grp-start">组内全部启动</button>
      <button class="btn sm danger" id="grp-stop">组内全部停止</button>
    </div>
    <div id="grp-body"></div>`;

  refreshGroupSelect(groups);
  document.getElementById('grp-select').addEventListener('change', (e) => {
    S.group = e.target.value;
    S.animNext = true;
    updateGroupBody();
  });
  document.getElementById('grp-start').addEventListener('click', () => groupControl(true));
  document.getElementById('grp-stop').addEventListener('click', () => groupControl(false));
  document.getElementById('grp-rename').addEventListener('click', () => renameGroup(S.group));
  document.getElementById('grp-del').addEventListener('click', () => deleteGroup(S.group));

  // Polling must only refresh the list in place - re-rendering the whole page flickers.
  S.update = function () {
    refreshGroupSelect(allGroups());
    updateGroupBody();
  };
  updateGroupBody();
}

function refreshGroupSelect(groups) {
  const sel = document.getElementById('grp-select');
  if (!sel) return;
  const wanted = groups.join('\u0001');
  if (sel.dataset.signature === wanted) return;
  sel.dataset.signature = wanted;
  sel.innerHTML = groups.length
    ? groups.map((g) => `<option value="${esc(g)}" ${g === S.group ? 'selected' : ''}>${esc(g)}</option>`).join('')
    : '<option value="">（还没有分组）</option>';
}

function updateGroupBody() {
  const host = document.getElementById('grp-body');
  if (!host) return;
  const groups = allGroups();
  const ids = (S.data.machines || []).filter((m) => groupOf(m.id) === S.group);
  if (!groups.length) {
    host.innerHTML = `<div class="empty-state"><b>还没有分组</b>去「总览」点机器卡片右下角的「+ 分组」创建第一个分组。</div>`;
  } else if (!ids.length) {
    host.innerHTML = `<div class="empty-state"><b>「${esc(S.group)}」里还没有机器</b>在总览页点卡片右下角的分组按钮把机器加进来。</div>`;
  } else {
    host.innerHTML = `<div class="m-cards">${ids.map(machineCard).join('')}</div>`;
  }
  const count = document.getElementById('grp-count');
  if (count) count.textContent = `${ids.length} 台机器`;
  bindGroupCardActions(host);
}

function bindGroupCardActions(host) {
  host.querySelectorAll('button[data-act]').forEach((btn) =>
    btn.addEventListener('click', async () => {
      const row = btn.closest('[data-id]');
      btn.disabled = true;
      try {
        await api('/api/machines/control', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ ids: [row.dataset.id], action: btn.dataset.act }),
        });
        refresh(true);
      } catch (e) {
        toast('操作失败：' + e.message, 'err');
      } finally {
        btn.disabled = false;
      }
    }),
  );
}

/* ---------------------------------------------------------------- group picker dialog */

function openGroupDialog(id) {
  const groups = allGroups();
  const current = groupOf(id);
  const wrap = document.createElement('div');
  wrap.className = 'modal';
  wrap.dataset.machineId = id;
  wrap.innerHTML = `
    <div class="modal-mask"></div>
    <div class="modal-body">
      <h2>选择分组</h2>
      <div class="g-list">
        ${groups
          .map(
            (g) => `<button class="g-choice ${g === current ? 'active' : ''}" data-g="${esc(g)}">${esc(g)}</button>`,
          )
          .join('')}
        ${current ? `<button class="g-choice danger" data-g="">移出分组</button>` : ''}
      </div>
      <div class="g-new">
        <input id="g-new-name" placeholder="新建分组，输入组名">
        <button class="btn sm primary" id="g-create">创建并加入</button>
      </div>
      <div class="g-foot">
        <span class="dim small">分组只影响面板显示，不会影响游戏内机器。</span>
        <button class="btn sm" id="g-cancel">取消</button>
      </div>
    </div>`;
  document.body.appendChild(wrap);
  requestAnimationFrame(() => wrap.classList.add('open'));
  function close() {
    wrap.classList.add('closing');
    setTimeout(() => wrap.remove(), 200);
  }
  wrap.querySelector('.modal-mask').addEventListener('click', close);
  wrap.querySelector('#g-cancel').addEventListener('click', close);
  wrap.querySelectorAll('.g-choice').forEach((b) =>
    b.addEventListener('click', () => assignGroup(id, b.getAttribute('data-g')).then(close)),
  );
  wrap.querySelector('#g-create').addEventListener('click', () => {
    const value = wrap.querySelector('#g-new-name').value.trim();
    if (!value) return;
    assignGroup(id, value).then(close);
  });
}

async function assignGroup(id, group) {
  const body = new URLSearchParams();
  body.set('id', id);
  body.set('group', group);
  body.set('note', metaEntry(id).note || '');
  await api('/api/machines/meta', { method: 'POST', body });
  toast(group ? '已加入「' + group + '」' : '已移出分组', 'ok');
  refresh(true);
}

/* delegated handlers for the new controls */
document.addEventListener('click', (e) => {
  const t = e.target;
  if (!t || !t.closest) return;
  const noteBtn = t.closest('[data-note-for]');
  if (noteBtn) {
    openNoteDialog(noteBtn.getAttribute('data-note-for'));
    return;
  }
  const groupBtn = t.closest('[data-group-for]');
  if (groupBtn) {
    openGroupDialog(groupBtn.getAttribute('data-group-for'));
    return;
  }
  const sub = t.closest('[data-sub]');
  if (sub) {
    S.sub = sub.getAttribute('data-sub');
    if (S.sub !== 'groups') S.group = '';
    S.animNext = true;
    renderPage();
  }
});

/* secondary tabs shared by both machine views */
function subTabs() {
  return `
    <div class="sub-tabs">
      <button data-sub="all" class="${S.sub === "groups" ? "" : "active"}">总览</button>
      <button data-sub="groups" class="${S.sub === "groups" ? "active" : ""}">组别</button>
    </div>`;
}

/* rename / delete a group (server side meta) */
async function renameGroup(oldName) {
  if (!oldName) return;
  const next = window.prompt('重命名分组', oldName);
  if (!next) return;
  const name = next.trim();
  if (!name || name === oldName) return;
  const ids = (S.data.machines || []).filter((m) => groupOf(m.id) === oldName).map((m) => m.id);
  for (const id of ids) {
    const body = new URLSearchParams();
    body.set('id', id);
    body.set('group', name);
    body.set('note', metaEntry(id).note || '');
    await api('/api/machines/meta', { method: 'POST', body: body });
  }
  S.group = name;
  toast('已重命名为「' + name + '」', 'ok');
  refresh(true);
}

async function deleteGroup(name) {
  if (!name) return;
  if (!window.confirm('删除分组「' + name + '」？组内机器会变成未分组（机器本身不受影响）。')) return;
  const ids = (S.data.machines || []).filter((m) => groupOf(m.id) === name).map((m) => m.id);
  for (const id of ids) {
    const body = new URLSearchParams();
    body.set('id', id);
    body.set('group', '');
    body.set('note', metaEntry(id).note || '');
    await api('/api/machines/meta', { method: 'POST', body: body });
  }
  S.group = '';
  toast('已删除分组「' + name + '」', 'ok');
  refresh(true);
}

/* ---------------------------------------------------------------- machine note dialog */

function openNoteDialog(id) {
  const entry = metaEntry(id);
  const wrap = document.createElement('div');
  wrap.className = 'modal';
  wrap.dataset.machineId = id;
  wrap.innerHTML = `
    <div class="modal-mask"></div>
    <div class="modal-body">
      <h2>机器备注</h2>
      <textarea id="note-text" class="drawer-input" rows="4" placeholder="例如：只跑铀矿 / 等换 HV 后拆掉 / 缺维护">${esc(entry.note || '')}</textarea>
      <div class="g-foot">
        <span class="dim small">备注只存在面板里，不影响游戏。</span>
        <span style="display:flex;gap:8px">
          <button class="btn sm" id="note-cancel">取消</button>
          <button class="btn sm primary" id="note-save">保存</button>
        </span>
      </div>
    </div>`;
  document.body.appendChild(wrap);
  requestAnimationFrame(() => wrap.classList.add('open'));
  const close = () => {
    wrap.classList.add('closing');
    setTimeout(() => wrap.remove(), 200);
  };
  wrap.querySelector('.modal-mask').addEventListener('click', close);
  wrap.querySelector('#note-cancel').addEventListener('click', close);
  wrap.querySelector('#note-save').addEventListener('click', async () => {
    const note = wrap.querySelector('#note-text').value.trim();
    const body = new URLSearchParams();
    body.set('id', id);
    body.set('group', entry.group || '');
    body.set('note', note);
    await api('/api/machines/meta', { method: 'POST', body });
    toast(note ? '备注已保存' : '备注已清空', 'ok');
    close();
    refresh(true);
  });
}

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

/* multiblock hatches: input/output buses, fluid, energy and maintenance hatches */
async function addHatchSection() {
  const drawer = document.querySelector('.drawer');
  if (!drawer || drawer.querySelector('#drawer-hatches')) return;
  const id = drawer.dataset.machineId;
  if (!id) return;
  try {
    const d = await api('/api/machine?id=' + encodeURIComponent(id));
    const list = d.hatches || [];
    if (!list.length) return;
    const content = drawer.querySelector('.drawer-content');
    if (!content) return;
    const box = document.createElement('div');
    box.id = 'drawer-hatches';
    box.innerHTML =
      `<h3>\u4ed3\u5ba4\uff08${list.length}\uff09</h3><div class="drawer-items">` +
      list
        .map((h) => {
          const items = (h.items || []).map((it) => `${esc(it.name)} x${it.count}`).join('\u3001');
          const fluids = (h.fluids || [])
            .map((f) => `${esc(f.name)} ${fmtShort(f.amount)}/${fmtShort(f.capacity)}L`)
            .join('\u3001');
          const detail = [items, fluids].filter(Boolean).join(' \u00b7 ');
          return `<div class="drawer-item"><b>${esc(h.kind)}</b><span class="dim small">${h.x}, ${h.y}, ${
            h.z
          }${h.info ? " \u00b7 " + esc(h.info) : ""}</span>${
            detail ? `<div class="dim small" style="margin-top:2px">${detail}</div>` : ''
          }</div>`;
        })
        .join('') +
      '</div>';
    content.appendChild(box);
  } catch (e) {}
}

/* ------------------------------------------------------------------ AE page */

function aeIcon() {
  return '/api/icon?item=appliedenergistics2:tile.BlockController&meta=0';
}

function aeNetCard(n) {
  const on = n.online;
  const p = (v) => (v == null ? '-' : Math.round(v));
  return `<div class="card ae-card" data-ae="${esc(n.id)}">
    <div class="ae-head">
      <img class="ae-logo" src="${aeIcon()}" alt="" onerror="this.style.display='none'">
      <div class="ae-title">
        <div class="m-name">${esc(n.label)}</div>
        <div class="m-sub">DIM ${n.dim} · ${n.x}, ${n.y}, ${n.z}</div>
      </div>
      <span class="chip ${on ? 'ok' : 'bad'}">${on ? '在线' : '离线'}</span>
    </div>
    <div class="ae-metrics">
      <div><span class="mk">耗电</span><b class="mono">${p(n.powerUsage)}</b> AE/t</div>
      <div><span class="mk">发电</span><b class="mono">${p(n.powerInjection)}</b> AE/t</div>
      <div><span class="mk">储能</span><b class="mono">${fmtShort(n.stored || 0)}</b></div>
      <div><span class="mk">设备</span><b class="mono">${n.deviceCount || 0}</b></div>
    </div>
    <div class="ae-actions">
      <button class="btn sm" data-ae-items="${esc(n.id)}">查看物品</button>
      <button class="btn sm" data-ae-tasks="${esc(n.id)}">合成任务</button>
      <button class="btn sm" data-ae-patterns="${esc(n.id)}">样板 / 下单</button>
      <button class="btn sm" data-ae-detail="${esc(n.id)}">网络详情</button>
      <button class="btn sm danger" data-ae-del="${esc(n.id)}">移除</button>
    </div>
  </div>`;
}

function renderAe(view) {
  view.innerHTML = `
    <div class="toolbar">
      <div class="seg" id="ae-tabs"></div>
      <span class="spacer grow"></span>
      <span class="dim small" id="ae-note"></span>
      <button class="btn sm primary" id="ae-add">添加网络</button>
    </div>
    <div id="ae-list" class="m-cards"></div>`;

  function load() {
    api('/api/ae/networks').then((d) => {
      const nets = d.networks || [];
      $('#ae-list').innerHTML = nets.length
        ? nets.map(aeNetCard).join('')
        : `<div class="empty-state"><b>还没有添加网络</b>点右上角“添加网络”，输入 AE 控制器坐标。</div>`;
      $('#ae-note').textContent = nets.length + ' 个网络';
      $$('#ae-list [data-ae-items]').forEach((b) =>
        b.addEventListener('click', () => openAeItems(b.dataset.aeItems)),
      );
      $$('#ae-list [data-ae-tasks]').forEach((b) =>
        b.addEventListener('click', () => openAeTasks(b.dataset.aeTasks)),
      );
      $$('#ae-list [data-ae-patterns]').forEach((b) =>
        b.addEventListener('click', () => openAePatterns(b.dataset.aePatterns)),
      );
      $$('#ae-list [data-ae-detail]').forEach((b) =>
        b.addEventListener('click', () => openAeDetail(b.dataset.aeDetail)),
      );
      $$('#ae-list [data-ae-del]').forEach((b) =>
        b.addEventListener('click', () => {
          if (!confirm('移除这个网络？')) return;
          api('/api/ae/remove?id=' + encodeURIComponent(b.dataset.aeDel), { method: 'POST' }).then(load);
        }),
      );
    });
    }

  $('#ae-add').addEventListener('click', () => openAeAdd(load));
  S.update = () => {
    if (document.hidden) return;
    const now = Date.now();
    if (now - (S._aeLast || 0) < 8000) return;
    S._aeLast = now;
    load();
  };
  S._aeLast = 0;
  S.update();
}

function aeFloor(v) {
  const n = parseFloat(String(v == null ? '0' : v).replace(',', '.'));
  return Number.isFinite(n) ? Math.floor(n) : 0;
}

function openAeAdd(done) {
  const wrap = document.createElement('div');
  wrap.className = 'drawer open';
  wrap.innerHTML = `<div class="drawer-mask"></div><aside class="drawer-body">
      <div class="drawer-head"><b>添加 AE 网络</b><button class="btn sm" id="ae-cancel">关闭</button></div>
      <div class="drawer-content">
        <div class="kv-grid">
          <div><span>标签</span><input id="ae-label" class="drawer-input" placeholder="例如 主网 / 矿物网"></div>
          <div><span>维度</span><input id="ae-dim" class="drawer-input" value="0"></div>
          <div><span>X</span><input id="ae-x" class="drawer-input" placeholder="控制器 X"></div>
          <div><span>Y</span><input id="ae-y" class="drawer-input" placeholder="控制器 Y"></div>
          <div><span>Z</span><input id="ae-z" class="drawer-input" placeholder="控制器 Z"></div>
        </div>
        <button class="btn sm primary" id="ae-save">搜索并添加</button>
        <div class="dim small" id="ae-msg" style="margin-top:8px"></div>
      </div></aside>`;
  document.body.appendChild(wrap);
  const close = () => wrap.remove();
  wrap.querySelector('.drawer-mask').addEventListener('click', close);
  wrap.querySelector('#ae-cancel').addEventListener('click', close);
  wrap.querySelector('#ae-save').addEventListener('click', () => {
    const q = new URLSearchParams({
      label: wrap.querySelector('#ae-label').value,
      dim: aeFloor(wrap.querySelector('#ae-dim').value),
      x: aeFloor(wrap.querySelector('#ae-x').value),
      y: aeFloor(wrap.querySelector('#ae-y').value),
      z: aeFloor(wrap.querySelector('#ae-z').value),
    });
    wrap.querySelector('#ae-msg').textContent = '搜索中…';
    api('/api/ae/networks?' + q.toString(), { method: 'POST' }).then((r) => {
      if (r.error) {
        wrap.querySelector('#ae-msg').textContent =
          r.error === 'not-an-ae-block' ? '这个坐标不是 AE 网络方块（控制器/接入点/接口）' : '添加失败：' + r.error;
        return;
      }
      close();
      if (done) done();
    });
  });
}

function openAeItems(id) {
  const wrap = document.createElement('div');
  wrap.className = 'drawer open';
  wrap.innerHTML = `<div class="drawer-mask"></div><aside class="drawer-body wide">
      <div class="drawer-head"><b>网络物品</b><button class="btn sm" id="ae-close">关闭</button></div>
      <div class="drawer-content">
        <div class="toolbar">
          <div class="seg" id="ae-kind">
            <button data-k="item" class="active">物品</button>
            <button data-k="fluid">流体</button>
          </div>
          <input id="ae-q" class="drawer-input" placeholder="搜索名称" style="max-width:220px">
          <span class="dim small" id="ae-count"></span>
        </div>
        <div id="ae-items"></div>
      </div></aside>`;
  document.body.appendChild(wrap);
  const close = () => wrap.remove();
  wrap.querySelector('.drawer-mask').addEventListener('click', close);
  wrap.querySelector('#ae-close').addEventListener('click', close);
  let kind = 'item';
  let timer = null;
  function load(refresh) {
    const q = wrap.querySelector('#ae-q').value;
    wrap.querySelector('#ae-count').textContent = '读取中…';
    api(
      `/api/ae/items?id=${encodeURIComponent(id)}&kind=${kind}&q=${encodeURIComponent(q)}${refresh ? '&refresh=1' : ''}`,
    ).then((d) => {
      if (d.scanning) {
        wrap.querySelector('#ae-count').textContent = `读取中 ${d.done || 0} / ${d.total || 0}`;
        setTimeout(() => load(false), 400);
        return;
      }
      if (d.error) {
        wrap.querySelector('#ae-items').innerHTML = `<div class="dim small">读取失败：${esc(d.error)}</div>`;
        return;
      }
      wrap.querySelector('#ae-count').textContent = `${d.total || 0} 种`;
      const rows = d.items || [];
      wrap.querySelector('#ae-items').innerHTML = rows.length
        ? `<div class="table-wrap"><table><thead><tr><th>名称</th><th class="num">数量</th><th></th></tr></thead><tbody>${rows
            .map(
              (i) => `<tr>
                <td>${esc(i.name)}<div class="dim small">${esc(i.nameEn || '')} \u00b7 ${esc(i.item || '')}@${i.meta != null ? i.meta : ''}</div></td>
                <td class="num mono">${fmtInt(i.count)}</td>
                <td><button class="btn sm" data-ae-order="${esc(i.key)}" data-ae-name="${esc(i.name)}">下单</button></td>
              </tr>`,
            )
            .join('')}</tbody></table></div>`
        : `<div class="dim small">没有匹配的物品</div>`;
      $$('#ae-items [data-ae-order]').forEach((b) =>
        b.addEventListener('click', () => openAeOrder(id, b.dataset.aeOrder, b.dataset.aeName)),
      );
    });
  }
  wrap.querySelectorAll('#ae-kind button').forEach((b) =>
    b.addEventListener('click', () => {
      kind = b.dataset.k;
      wrap.querySelectorAll('#ae-kind button').forEach((x) => x.classList.toggle('active', x === b));
      load();
    }),
  );
  wrap.querySelector('#ae-q').addEventListener('input', () => {
    clearTimeout(timer);
    timer = setTimeout(load, 250);
  });
  load();
}

function openAeDetail(id) {
  api('/api/ae/detail?id=' + encodeURIComponent(id)).then((n) => {
    if (!n || n.error) return;
    const devs = n.devices || [];
    const wrap = document.createElement('div');
    wrap.className = 'drawer open';
    wrap.innerHTML = `<div class="drawer-mask"></div><aside class="drawer-body">
        <div class="drawer-head"><b>${esc(n.label)}</b><button class="btn sm" id="ae-close">关闭</button></div>
        <div class="drawer-content">
          <div class="kv-grid">
            <div><span>状态</span><b>${n.online ? '在线' : '离线'}</b></div>
            <div><span>控制器</span><b>${esc(n.controller || '-')}</b></div>
            <div><span>耗电</span><b class="mono">${Math.round(n.powerUsage || 0)} AE/t</b></div>
            <div><span>发电</span><b class="mono">${Math.round(n.powerInjection || 0)} AE/t</b></div>
            <div><span>储能</span><b class="mono">${fmtShort(n.stored || 0)} / ${fmtShort(n.capacity || 0)}</b></div>
            <div><span>合成 CPU</span><b>${n.cpus || 0}</b></div>
          </div>
          <h3>合成 CPU（${(n.crafting || []).length}）</h3>
          ${
            (n.crafting || []).length
              ? `<div class="table-wrap"><table><thead><tr><th>CPU</th><th>状态</th><th>正在合成</th><th class="num">剩余</th><th class="num">总量</th><th class="num">协处理</th></tr></thead><tbody>${(n.crafting || [])
                  .map(
                    (c) => `<tr>
                      <td>${esc(c.name || '')}</td>
                      <td>${c.busy ? '<span class="chip bad">运行中</span>' : '<span class="chip ok">空闲</span>'}</td>
                      <td>${esc(c.output || '-')}</td>
                      <td class="num mono">${c.remaining != null ? fmtInt(c.remaining) : '-'}</td>
                      <td class="num mono">${c.start != null ? fmtInt(c.start) : '-'}</td>
                      <td class="num mono">${c.co || 0}</td>
                    </tr>`,
                  )
                  .join('')}</tbody></table></div>`
              : '<div class="dim small">没有合成 CPU</div>'
          }
          <h3>连接设备（${n.deviceCount || 0}）</h3>
          ${
            devs.length
              ? `<div class="table-wrap"><table><tbody>${devs
                  .map((x) => `<tr><td>${esc(x.name)}</td><td class="num mono">${x.count}</td></tr>`)
                  .join('')}</tbody></table></div>`
              : '<div class="dim small">无</div>'
          }
        </div></aside>`;
    document.body.appendChild(wrap);
    const close = () => wrap.remove();
    wrap.querySelector('.drawer-mask').addEventListener('click', close);
    wrap.querySelector('#ae-close').addEventListener('click', close);
  });
}

/* ------------------------------------------------------------- AE ordering */

function openAeOrder(netId, key, name) {
  const wrap = document.createElement('div');
  wrap.className = 'drawer open';
  wrap.innerHTML = `<div class="drawer-mask"></div><aside class="drawer-body">
      <div class="drawer-head"><b>下单：${esc(name || key)}</b><button class="btn sm" id="ord-close">关闭</button></div>
      <div class="drawer-content">
        <div class="kv-grid">
          <div><span>数量</span><input id="ord-amount" class="drawer-input" value="64"></div>
          <div><span>库存</span><b id="ord-stock">-</b></div>
          <div><span>CPU 字节</span><b id="ord-bytes">-</b></div>
          <div><span>空闲 CPU</span><b id="ord-cpu">-</b></div>
        </div>
        <h3>需要的原料</h3>
        <div id="ord-needs" class="dim small">计算中…</div>
        <div style="display:flex;gap:8px;margin-top:10px">
          <button class="btn sm" id="ord-refresh">刷新库存</button>
          <button class="btn sm primary" id="ord-submit" disabled>确认下单</button>
        </div>
        <div class="dim small" id="ord-msg" style="margin-top:8px"></div>
      </div></aside>`;
  document.body.appendChild(wrap);
  const close = () => wrap.remove();
  wrap.querySelector('.drawer-mask').addEventListener('click', close);
  wrap.querySelector('#ord-close').addEventListener('click', close);
  const msg = (s) => (wrap.querySelector('#ord-msg').textContent = s);

  function pollPlan(token, tries) {
    if (tries > 120) {
      msg('计算超时：AE 合成计算没有在 60 秒内完成');
      return;
    }
    api(`/api/ae/planpoll?id=${encodeURIComponent(netId)}&token=${encodeURIComponent(token)}`).then((d) => {
      if (d.error) return msg('查询失败：' + d.error);
      if (d.pending) {
        msg('计算中… ' + tries * 0.5 + 's');
        return setTimeout(() => pollPlan(token, tries + 1), 500);
      }
      wrap.querySelector('#ord-stock').textContent = fmtInt(d.stock || 0);
      wrap.querySelector('#ord-bytes').textContent = fmtShort(d.bytes || 0);
      const cpus = d.cpus || [];
      const free = cpus.filter((c) => !c.busy).length;
      wrap.querySelector('#ord-cpu').textContent = free + ' / ' + cpus.length;
      const needs = d.needs || [];
      wrap.querySelector('#ord-needs').innerHTML = needs.length
        ? `<div class="table-wrap"><table><tbody>${needs
            .map(
              (n) =>
                `<tr><td>${esc(n.name)}</td><td class="num mono">${fmtInt(n.count)} <span class="dim">(库存 ${fmtInt(
                  n.stock || 0,
                )})</span></td></tr>`,
            )
            .join('')}</tbody></table></div>`
        : '无需额外原料';
      const btn = wrap.querySelector('#ord-submit');
      btn.disabled = false;
      msg(free > 0 ? '' : '没有空闲 CPU，仍可提交（会排队）');
    });
  }

  function plan() {
    const amount = Math.max(1, parseInt(wrap.querySelector('#ord-amount').value || '1', 10));
    wrap.querySelector('#ord-submit').disabled = true;
    msg('计算中…');
    api(`/api/ae/plan?id=${encodeURIComponent(netId)}&key=${encodeURIComponent(key)}&amount=${amount}`).then((d) => {
      if (d.error) return msg('查询失败：' + d.error);
      if (d.token) pollPlan(d.token, 0);
    });
  }
  wrap.querySelector('#ord-amount').addEventListener('change', plan);
  wrap.querySelector('#ord-refresh').addEventListener('click', plan);
  plan();

  wrap.querySelector('#ord-submit').addEventListener('click', () => {
    const amount = Math.max(1, parseInt(wrap.querySelector('#ord-amount').value || '1', 10));
    if (!confirm(`确认下单 ${amount} 个「${name || key}」？`)) return;
    msg('提交中…');
    api(
      `/api/ae/order?id=${encodeURIComponent(netId)}&key=${encodeURIComponent(key)}&amount=${amount}`,
      { method: 'POST' },
    ).then((d) => {
      if (d.error) return msg('下单失败：' + d.error);
      if (!d.token) return msg('下单失败：没有任务令牌');
      pollOrder(d.token, 0);
    });
  });

  function pollOrder(token, tries) {
    if (tries > 120) return msg('提交超时');
    api(`/api/ae/orderpoll?id=${encodeURIComponent(netId)}&token=${encodeURIComponent(token)}`).then((d) => {
      if (d.error) return msg('下单失败：' + d.error);
      if (d.pending) return setTimeout(() => pollOrder(token, tries + 1), 500);
      msg(`已提交到 CPU ${d.cpu || ''}（任务 ${d.id || ''}）`);
    });
  }
}


function openAePatterns(id) {
  const wrap = document.createElement('div');
  wrap.className = 'drawer open';
  wrap.innerHTML = `<div class="drawer-mask"></div><aside class="drawer-body wide">
      <div class="drawer-head"><b>样板 / 可合成</b><button class="btn sm" id="pp-close">关闭</button></div>
      <div class="drawer-content">
        <div class="toolbar">
          <button class="btn sm primary" id="pp-scan">扫描样板</button>
          <input id="pp-q" class="drawer-input" placeholder="筛选产物" style="max-width:220px" disabled>
          <span class="dim small" id="pp-count">尚未扫描</span>
        </div>
        <div class="dim small" style="margin-bottom:8px">扫描会遍历所有样板供应器，只在需要时点一次；结果缓存 5 分钟。</div>
        <div id="pp-list"></div>
      </div></aside>`;
  document.body.appendChild(wrap);
  const close = () => wrap.remove();
  wrap.querySelector('.drawer-mask').addEventListener('click', close);
  wrap.querySelector('#pp-close').addEventListener('click', close);
  let rows = [];
  function render() {
    const q = (wrap.querySelector('#pp-q').value || '').toLowerCase();
    const list = q ? rows.filter((r) => (r.name || '').toLowerCase().includes(q) || (r.key || '').toLowerCase().includes(q)) : rows;
    wrap.querySelector('#pp-list').innerHTML = list.length
      ? `<div class="table-wrap"><table><thead><tr><th>可合成</th><th class="num">样板数</th><th class="num">每次产出</th><th></th></tr></thead><tbody>${list
          .map(
            (r) => `<tr>
              <td>${esc(r.name)}</td>
              <td class="num mono">${r.patterns}</td>
              <td class="num mono">${fmtInt(r.per)}</td>
              <td><button class="btn sm" data-pp-order="${esc(r.key)}" data-pp-name="${esc(r.name)}">下单</button></td>
            </tr>`,
          )
          .join('')}</tbody></table></div>`
      : `<div class="dim small">${rows.length ? '没有匹配项' : '还没有扫描'}</div>`;
    $$('#pp-list [data-pp-order]').forEach((b) =>
      b.addEventListener('click', () => openAeOrder(id, b.dataset.ppOrder, b.dataset.ppName)),
    );
  }
  function scan(refresh) {
    api(`/api/ae/providers?id=${encodeURIComponent(id)}${refresh ? '&refresh=1' : ''}`).then((d) => {
      if (d.error) {
        wrap.querySelector('#pp-count').textContent = '扫描失败：' + d.error;
        return;
      }
      if (d.scanning) {
        wrap.querySelector('#pp-count').textContent = `扫描中 ${d.done || 0} / ${d.total || 0} 个供应器`;
        setTimeout(() => scan(false), 600);
        return;
      }
      rows = d.craftable || [];
      wrap.querySelector('#pp-count').textContent = `${d.total || 0} 种可合成`;
      wrap.querySelector('#pp-q').disabled = false;
      render();
    });
  }
  wrap.querySelector('#pp-scan').addEventListener('click', () => scan(true));
  wrap.querySelector('#pp-q').addEventListener('input', render);
  scan(false);
}

function openAeTasks(id) {
  const wrap = document.createElement('div');
  wrap.className = 'drawer open';
  wrap.innerHTML = `<div class="drawer-mask"></div><aside class="drawer-body">
      <div class="drawer-head"><b>合成任务</b><button class="btn sm" id="tk-close">关闭</button></div>
      <div class="drawer-content">
        <div class="dim small" id="tk-note">每 2 秒刷新一次</div>
        <div id="tk-list" style="margin-top:8px"></div>
      </div></aside>`;
  document.body.appendChild(wrap);
  const close = () => { clearInterval(timer); wrap.remove(); };
  wrap.querySelector('.drawer-mask').addEventListener('click', close);
  wrap.querySelector('#tk-close').addEventListener('click', close);
  let timer = null;
  function render(cpus) {
    wrap.querySelector('#tk-list').innerHTML = cpus.length
      ? cpus
          .map((c) => {
            const pct = c.percent || 0;
            return `<div class="card" style="margin-bottom:10px;padding:12px">
              <div style="display:flex;justify-content:space-between;align-items:baseline">
                <b>${esc(c.name || 'CPU')}</b>
                <span class="dim small">${c.busy ? '运行中' : '空闲'} · ${c.co || 0} 协处理 · ${fmtShort(
                  c.storage || 0,
                )} 字节</span>
              </div>
              ${
                c.output
                  ? `<div style="margin-top:6px">正在合成 <b>${esc(c.output)}</b></div>
                     <div class="progress ${c.busy ? 'run' : 'stop'}" style="margin-top:8px"><i style="width:${pct}%"></i></div>
                     <div class="dim small" style="margin-top:4px">${pct}% · 已完成 ${fmtInt(
                       c.done || 0,
                     )} / ${fmtInt(c.start || 0)} · 剩余 ${fmtInt(c.remaining || 0)}</div>
                     ${
                       (c.needs || []).length
                         ? `<div class="dim small" style="margin-top:8px">需要的原料：${(c.needs || [])
                             .map((n) => `${esc(n.name)} x${fmtInt(n.count)}`)
                             .join('、')}</div>`
                         : ''
                     }
                     ${
                       c.task
                         ? `<button class="btn sm danger" data-tk-cancel="${esc(c.task)}" style="margin-top:8px">取消任务</button>`
                         : '<div class="dim small" style="margin-top:6px">该任务由游戏内发起，面板只能观察</div>'
                     }`
                  : '<div class="dim small" style="margin-top:6px">空闲</div>'
              }
            </div>`;
          })
          .join('')
      : '<div class="dim small">没有合成 CPU</div>';
    $$('#tk-list [data-tk-cancel]').forEach((b) =>
      b.addEventListener('click', () => {
        if (!confirm('取消这个合成任务？')) return;
        api(`/api/ae/cancel?id=${encodeURIComponent(id)}&task=${encodeURIComponent(b.dataset.tkCancel)}`, {
          method: 'POST',
        }).then(() => load());
      }),
    );
  }
  function load() {
    api(`/api/ae/tasks?id=${encodeURIComponent(id)}`).then((d) => {
      if (d.error) {
        wrap.querySelector('#tk-list').innerHTML = `<div class="dim small">读取失败：${esc(d.error)}</div>`;
        return;
      }
      render(d.cpus || []);
    });
  }
  load();
  timer = setInterval(load, 2000);
}

/* ------------------------------------------------------------- modules page */

function iconOf(m) {
  const raw = (m.pageIcon || '').trim();
  const svg = raw.startsWith('<svg') ? raw : ICONS[raw] || ICONS.plugin;
  return svg
    .replace('<svg', '<svg class="nav-svg" width="20" height="20"')
    .replace(/class="nav-svg"/, 'class="nav-svg"');
}

function renderModules(view) {
  // build once, then only refresh the numbers: render() runs on every state poll
  if (view.dataset.modPage === '1') return;
  view.dataset.modPage = '1';
  view.innerHTML = `<div class="card">
      <h2>模块</h2>
      <div class="dim small" id="mod-folder">读取中…</div>
      <div class="dim small" id="mod-diag" style="margin-top:4px"></div>
      <div id="mod-list" style="margin-top:12px"></div>
      <div style="display:flex;gap:8px;margin-top:12px">
        <button class="btn sm" id="mod-reload-all">重新加载全部</button>
        <button class="btn sm" id="mod-refresh">刷新列表</button>
      </div>
      <div class="dim small" style="margin-top:10px">
        把 jar 放进上面那个目录即可；不会自动扫描，点按钮才加载。模块声明 page() 后会在侧边栏多一个入口。
      </div>
    </div>`;
  const list = view.querySelector('#mod-list');
  const rel = (jar) =>
    api('/api/modules/reload' + (jar ? '?jar=' + encodeURIComponent(jar) : ''), { method: 'POST' }).then(() =>
      load(),
    );
  view.querySelector('#mod-reload-all').addEventListener('click', () => rel());
  view.querySelector('#mod-refresh').addEventListener('click', () => load());
  let lastSig = '';
  async function load() {
    const folder = view.querySelector('#mod-folder');
    const diag = view.querySelector('#mod-diag');
    let d;
    try {
      d = await api('/api/modules');
    } catch (e) {
      folder.textContent = '接口不可用';
      if (diag) diag.textContent = String(e && e.message ? e.message : e) + '（服务端 jar 可能不是最新版）';
      list.innerHTML = '<div class="dim small">无法读取模块列表：/api/modules 请求失败。</div>';
      return;
    }
    if (!d || (!d.folder && d.error)) {
      folder.textContent = '接口不可用';
      if (diag) diag.textContent = String((d && d.error) || '') + '（服务端 jar 可能不是最新版）';
      list.innerHTML = '<div class="dim small">无法读取模块列表：/api/modules 返回异常。</div>';
      return;
    }
    folder.textContent = d.folder ? '目录：' + d.folder : '';
    if (diag)
      diag.textContent = `存在：${d.exists ? '是' : '否'} · 可读：${d.readable ? '是' : '否'} · jar 数：${
        d.jarCount || 0
      } · 已加载：${d.loaded || 0}`;
    const mods = d.modules || [];
    const sig = JSON.stringify(mods.map((m) => [m.jar, m.ok, m.status, m.error]));
    syncModuleNav(mods);
    if (sig === lastSig) return;
    lastSig = sig;
    list.innerHTML = mods.length
      ? `<div class="table-wrap"><table><thead><tr><th>图标</th><th>模块</th><th>文件</th><th>状态</th><th></th></tr></thead><tbody>${mods
          .map(
            (m) => `<tr>
              <td><span class="mod-ico-wrap">${iconOf(m)}</span></td>
              <td>${esc(m.pageLabel || m.name || m.id || m.jar)}</td>
              <td class="dim small">${esc(m.jar)}</td>
              <td>${
                m.ok
                  ? `<span class="chip ok">${esc(m.status || '已加载')}</span>`
                  : `<span class="chip bad">${esc(m.error || '加载失败')}</span>`
              }</td>
              <td>
                ${m.pageId ? `<button class="btn sm" data-mod-open="${esc(m.pageId)}">打开</button>` : ''}
                <button class="btn sm" data-mod-reload="${esc(m.jar)}">重载</button>
              </td>
            </tr>`,
          )
          .join('')}</tbody></table></div>`
      : '<div class="dim small">还没有模块。把 jar 放进上面那个目录即可。</div>';
    $$('#mod-list [data-mod-reload]').forEach((b) =>
      b.addEventListener('click', () => rel(b.dataset.modReload)),
    );
    $$('#mod-list [data-mod-open]').forEach((b) =>
      b.addEventListener('click', () => {
        S.page = 'ext:' + b.dataset.modOpen;
        render();
      }),
    );
  }
  load();
}

/** Adds/removes sidebar entries for modules that declare a page. */

let _modNavAt = 0;
function refreshModuleNav(force) {
  const now = Date.now();
  if (!force && now - _modNavAt < 15000) return;
  _modNavAt = now;
  api('/api/modules')
    .then((d) => {
      if (d && d.modules) syncModuleNav(d.modules);
    })
    .catch(() => {});
}

function syncModuleNav(mods) {
  const nav = document.querySelector('#nav') || document.querySelector('nav');
  if (!nav) return;
  $$('#nav [data-mod-nav]').forEach((el) => el.remove());
  const anchor =
    nav.querySelector('[data-page="modules"]') ||
    nav.querySelector('[data-page="settings"]') ||
    null;
  const list = mods.filter((m) => m.ok && m.pageId);
  let prev = anchor;
  list.forEach((m) => {
    const btn = document.createElement('button');
    btn.setAttribute('data-mod-nav', m.pageId);
    btn.setAttribute('data-page', 'ext:' + m.pageId);
    btn.className = S.page === 'ext:' + m.pageId ? 'active' : '';
    btn.innerHTML = iconOf(m) + `<span>${esc(m.pageLabel || m.id)}</span>`;
    btn.addEventListener('click', () => {
      location.hash = '#/ext:' + m.pageId;
    });
    if (prev && prev.parentNode) {
      prev.insertAdjacentElement('afterend', btn);
      prev = btn;
    } else nav.appendChild(btn);
  });
}

function renderModulePage(view, id) {
  // keep the page as-is across state polls; only the module's own refresh button reloads it
  if (view.dataset.modPageId === id) return;
  view.dataset.modPageId = id;
  view.innerHTML = `<div class="card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
        <b>${esc(S.page.slice(4))}</b>
        <button class="btn sm" id="mod-page-refresh">刷新页面</button>
      </div>
      <div id="mod-page-body"><div class="dim small">加载中…</div></div>
    </div>`;
  const host = view.querySelector('#mod-page-body');
  function load() {
    host.innerHTML = '<div class="dim small">加载中…</div>';
    fetch('/api/ext/' + encodeURIComponent(id) + '/__view?t=' + Date.now())
      .then((r) => r.text())
      .then((html) => {
        const doc = new DOMParser().parseFromString(html, 'text/html');
        host.innerHTML = doc.body.innerHTML;
        // declarative actions: no module script is ever executed
        host.querySelectorAll('[data-mod-call]').forEach((btn) => {
          btn.addEventListener('click', async () => {
            const out = host.querySelector('#out') || host.querySelector('[data-mod-out]');
            const params = new URLSearchParams();
            (btn.dataset.modInput || '')
              .split(',')
              .filter(Boolean)
              .forEach((key) => {
                const field = host.querySelector('#' + key);
                params.set(key, field ? field.value : '');
              });
            const url = `/api/ext/${encodeURIComponent(id)}/${btn.dataset.modCall}?${params}`;
            if (out) out.textContent = '请求中…';
            try {
              const r = await fetch(url, { method: btn.dataset.modMethod || 'GET' });
              const text = await r.text();
              if (btn.dataset.modCall === 'log') {
                const box = host.querySelector('#chatlog');
                try {
                  const rows = JSON.parse(text);
                  if (box)
                    box.innerHTML = rows
                      .map(
                        (x) =>
                          `<div><span class="dim small">${new Date(x.t).toLocaleTimeString()}</span> <b>${
                            x.who
                          }</b> ${x.text}</div>`,
                      )
                      .join('');
                } catch (e) {
                  if (box) box.textContent = text;
                }
              } else if (out) out.textContent = text;
            } catch (err) {
              if (out) out.textContent = '请求失败：' + (err && err.message ? err.message : err);
            }
          });
        });
      })
      .catch((e) => {
        host.innerHTML = `<div class="dim small">模块页面加载失败：${esc(String(e && e.message ? e.message : e))}</div>`;
      });
  }
  view.querySelector('#mod-page-refresh').addEventListener('click', load);
  load();
}
