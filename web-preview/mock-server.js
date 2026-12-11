'use strict';

/**
 * Local preview server for the dashboard UI.
 *
 * Serves the real web assets out of src/assets/gtnhdash/web and fakes /api/* with data shaped
 * exactly like DashboardState's JSON, so the UI can be developed and screenshotted without
 * launching Minecraft.
 *
 *   node web-preview/mock-server.js [port]
 */

const http = require('http');
const fs = require('fs');
const path = require('path');

function uiJson() { return Object.assign({}, UI, { background: UI.background }); }
const PORT = Number(process.argv[2] || 8791);
const TOKEN = 'demo-token';
const WEB = path.join(__dirname, '..', 'src', 'assets', 'gtnhdash', 'web');

const UI = { theme: 'dark', accent: '#ffb02e', background: '', bgOpacity: 0.35, bgBlur: 0, bgDim: 0.55, motion: true };
let BG = null;
let META = { '0:10:64:-20': { group: '蒸汽机', note: '只跑矿石' } };

const MACHINES = [
  ['Large Chemical Reactor', 'multi', 'running', 0, 10, 64, -20, 540, 1200, 8192, 3.2e6, 6.4e7],
  ['Electric Blast Furnace', 'multi', 'running', -1, 128, 40, 12, 210, 800, 1920, 8.1e5, 2.5e7],
  ['Multi Smelter', 'multi', 'running', 0, 24, 70, 8, 320, 512, 2048, 1.2e6, 1.2e7],
  ['Assembly Line', 'multi', 'running', 0, -12, 65, 33, 900, 2400, 30720, 1.4e7, 9.8e7],
  ['Vacuum Freezer', 'multi', 'running', 0, 6, 66, -40, 96, 400, 480, 3.4e5, 8.0e6],
  ['Implosion Compressor', 'multi', 'idle', 0, 40, 66, 51, 0, 0, 0, 6.2e5, 6.2e6],
  ['Distillation Tower', 'multi', 'stopped', 0, 66, 70, 17, 0, 0, 0, 2.1e6, 3.2e7],
  ['Industrial Centrifuge', 'single', 'idle', 0, 12, 64, 4, 0, 0, 0, 1.1e5, 1.6e6],
];

const EXTRA = [
  { zh: '大型化学反应釜', tier: 4, voltage: 512, amps: 2, recipe: '精炼矿 x4' },
  { zh: '工业高炉', tier: 5, voltage: 512, amps: 2, recipe: '钢锭 x2' },
  { zh: '工业熔炉', tier: 6, voltage: 128, amps: 2, recipe: '退火铜锭 x8' },
  { zh: '装配线', tier: 7, voltage: 8192, amps: 2, recipe: '精密电路板 x1' },
  { zh: '真空冷冻机', tier: 8, voltage: 128, amps: 2, recipe: '液态氧 1000L' },
  { zh: '爆炸压缩机', tier: 4, voltage: 512, amps: 2, recipe: '' },
  { zh: '蒸馏塔', tier: 5, voltage: 512, amps: 3, recipe: '' },
  { zh: '工业离心机', tier: 4, voltage: 32, amps: 2, recipe: '' },
];
const TIERS = ['ULV', 'LV', 'MV', 'HV', 'EV', 'IV', 'LuV', 'ZPM', 'UV', 'UHV', 'UEV', 'UIV', 'UMV', 'UXV'];

let machines = MACHINES.map((m, i) => ({
  id: `${m[3]}:${m[4]}:${m[5]}:${m[6]}`,
  name: m[0],
  kind: m[1],
  status: m[2],
  dim: m[3],
  x: m[4],
  y: m[5],
  z: m[6],
  progress: m[7],
  total: m[8],
  euT: m[9],
  buffer: m[10],
  capacity: m[11],
  owner: '7e1c2f88-2a4a-4f2c-9a3e-51d6c4a1b000',
  ownerName: 'Steve',
  active: m[2] === 'running',
  enabled: m[2] !== 'stopped',
  formed: m[2] !== 'unformed',
  output: m[2] === 'running' ? 'Refined Ore x4' : '',
  shutdown: m[2] === 'stopped' ? 'Structure incomplete' : '',
  info: ['Progress: ' + (m[8] ? Math.round((m[7] / m[8]) * 1000) / 10 + '%' : '0%')],
  nameZh: EXTRA[i].zh,
  tier: EXTRA[i].tier,
  tierName: TIERS[EXTRA[i].tier],
  voltage: EXTRA[i].voltage,
  amps: EXTRA[i].amps,
  recipe: EXTRA[i].recipe,
  shutdownId: m[2] === 'stopped' ? 'structure_incomplete' : '',
  iconItem: 'gregtech:gt.blockmachines',
  iconMeta: 1000 + i,
  category: i % 3 === 0 ? 'steam' : 'electric',
  iconKey: ['MTELargeChemicalReactor','MTEElectricBlastFurnace','MTEMultiFurnace','MTEAssemblyLine','MTEVacuumFreezer','MTEImplosionCompressor','MTEDistillationTower','MTEIndustrialCentrifuge'][i],
}));

const PLAYERS = [
  { name: 'Steve', uuid: '7e1c2f88-2a4a-4f2c-9a3e-51d6c4a1b000', health: 18.5, food: 17, armor: 15, dim: 0, x: 12.4, y: 65, z: -19.8, gamemode: 'survival', op: true, flying: false },
  { name: 'Alex', uuid: '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d', health: 20, food: 20, armor: 20, dim: 0, x: -120.2, y: 70, z: 88.1, gamemode: 'creative', op: true, flying: true },
  { name: 'Miao', uuid: 'ffeeddcc-bbaa-9988-7766-554433221100', health: 11, food: 9, armor: 5, dim: -1, x: 30.5, y: 40, z: -70.2, gamemode: 'survival', op: false, flying: false },
];

const ITEMS = [
  ['gregtech:gt.metaitem.01', 'Steel Ingot', 64, 0], ['gregtech:gt.metaitem.01', 'Aluminium Ingot', 48, 1],
  ['minecraft:iron_ingot', 'Iron Ingot', 32], ['minecraft:diamond', 'Diamond', 12],
  ['gregtech:gt.blockmachines', 'Large Chemical Reactor', 1], ['minecraft:redstone', 'Redstone', 64],
  ['gregtech:gt.metaitem.02', 'LV Circuit', 16], ['minecraft:gold_ingot', 'Gold Ingot', 9],
  ['minecraft:emerald', 'Emerald', 3], ['gregtech:gt.metaitem.01', 'Tungstensteel Ingot', 22, 10],
  ['minecraft:coal', 'Coal', 64], ['minecraft:glass', 'Glass', 64],
  ['gregtech:gt.metaitem.01', 'Silicon Plate', 7, 100], ['minecraft:bread', 'Bread', 5],
  ['minecraft:torch', 'Torch', 30], ['minecraft:stone', 'Stone', 64],
];

function invFor(index) {
  const main = [];
  for (let i = 0; i < 36; i++) {
    const it = ITEMS[(i + index * 3) % ITEMS.length];
    main.push(i % 5 === 3 ? { id: null } : { id: it[0], name: it[1], count: it[2], damage: it[3] || 0, maxDamage: 0, custom: false });
  }
  const armor = [
    { id: 'gregtech:gt.metaitem.02', name: 'Nano Helmet', count: 1, damage: 12, maxDamage: 400, custom: false },
    { id: 'gregtech:gt.metaitem.02', name: 'Nano Chestplate', count: 1, damage: 40, maxDamage: 640, custom: false },
    { id: 'gregtech:gt.metaitem.02', name: 'Nano Leggings', count: 1, damage: 20, maxDamage: 600, custom: false },
    { id: 'gregtech:gt.metaitem.02', name: 'Rubber Boots', count: 1, damage: 0, maxDamage: 200, custom: false },
  ];
  return { main, armor, selected: 4 + index };
}

const mockAlerts = [];
let alertsCleared = false;
const T0 = 123456;
function points(windowId, n = 60) {
  const span = [6000, 72000, 576000, 1728000, 12096000][windowId] || 6000;
  const step = span / n;
  const out = [];
  let base = 1.32e12;
  for (let i = 0; i < n; i++) {
    base += Math.sin(i / 5) * 9e9 + (i % 7 === 0 ? -4e9 : 0) + 1.2e9;
    out.push([T0 - (n - i) * step, Math.max(1000, base), 3200 + Math.sin(i / 3) * 1800]);
  }
  return out;
}

function state() {
  const running = machines.filter((m) => m.status === 'running');
  return {
    generatedAt: Date.now(),
    revision: 42,
    server: {
      memUsedMB: 3870, memMaxMB: 8192, chunks: 1421, entities: 287, tps: 19.87, tickMs: 1.6, uptimeTicks: 402133, players: PLAYERS.length, modVersion: '1.0.0',
      gtswn: true, gtswnVersion: 'v2.1.55', allowControl: true, exposeInventories: true,
      scanIntervalTicks: 40, controls: 17, worldTime: 128000,
    },
    dims: [{ dim: -1, name: 'Nether' }, { dim: 0, name: 'Overworld' }],
    network: {
      owner: PLAYERS[0].uuid, ownerName: 'Steve', eu: '1342177280000', eut: 4096, avgEut: 3721.5, hasAvg: true,
      source: 'gtswn', online: true, sampleTick: T0, window: 0, windowName: '5m',
      points: points(0), ticksBetweenTransfer: 2000, energyAdditions: 4,
    },
    summary: {
      machines: machines.length, running: running.length,
      idle: machines.filter((m) => m.status === 'idle').length,
      stopped: machines.filter((m) => m.status === 'stopped').length,
      unformed: 0, euT: running.reduce((a, m) => a + m.euT, 0), buffer: machines.reduce((a, m) => a + m.buffer, 0),
    },
      meta: { groups: Array.from(new Set(Object.values(META).map((v) => v.group).filter(Boolean))), meta: META },
    alertSeq: 2 + mockAlerts.length,
    alerts: [
      { seq: 1, machine: '0:66:70:17', name: '蒸馏塔', reason: 'Power loss', shutdownId: 'power_loss', at: Date.now() - 180000, dim: 0, x: 66, y: 70, z: 17 },
      { seq: 2, machine: '0:40:66:51', name: '爆炸压缩机', reason: 'Power loss', shutdownId: 'power_loss', at: Date.now() - 42000, dim: 0, x: 40, y: 66, z: 51 },
      ...mockAlerts,
    ],
    machines,
    players: PLAYERS.map((p, i) => Object.assign({}, p, { maxHealth: 20, creative: p.gamemode === 'creative', inventory: invFor(i) })),
  };
}

const TYPES = { '.html': 'text/html; charset=utf-8', '.js': 'application/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8' };

const server = http.createServer((req, res) => {
  const url = new URL(req.url, 'http://localhost');
  const loginMode = process.env.MOCK_LOGIN === '1';
  const auth = !loginMode || req.headers.authorization === `Bearer ${TOKEN}` || url.searchParams.get('token') === TOKEN;

  if (url.pathname === '/api/icon') {
    const item = url.searchParams.get('item') || 'unknown';
    const meta = Number(url.searchParams.get('meta') || 0);
    const machine = url.searchParams.get('machine') || '';
    const kind = url.searchParams.get('kind') || '';
    const tier = Math.max(0, Math.min(8, Number(url.searchParams.get('tier') || 0)));
    if (url.searchParams.get('iso') === '1') {
      const tn = url.searchParams.get('tn') || '';
      const p = path.join(__dirname, 'assets', tn && fs.existsSync(path.join(__dirname, 'assets', 'tier-' + tn + '.png')) ? 'tier-' + tn + '.png' : 'iso' + (((Math.abs(Number(url.searchParams.get('tier') || 0)) + (machine.length % 8)) % 8) + 1) + '.png');
      return fs.readFile(p, (err, data) => {
        if (err) { res.writeHead(404, { 'Content-Type': 'text/plain' }); return res.end('no iso'); }
        res.writeHead(200, { 'Content-Type': 'image/png', 'Cache-Control': 'public, max-age=3600' });
        res.end(data);
      });
    }
    if (kind === 'side') {
      const p = path.join(__dirname, '..', 'src', 'assets', 'gtnhdash', 'casing', 't' + tier + '.png');
      return fs.readFile(p, (err, data) => {
        if (err) { res.writeHead(404, { 'Content-Type': 'text/plain' }); return res.end('no casing'); }
        res.writeHead(200, { 'Content-Type': 'image/png', 'Cache-Control': 'public, max-age=3600' });
        res.end(data);
      });
    }
    if (machine) {
      const bundled = path.join(__dirname, '..', 'src', 'assets', 'gtnhdash', 'machines', machine + '.png');
      if (fs.existsSync(bundled)) {
        return fs.readFile(bundled, (err, data) => {
          if (err) {
            res.writeHead(404, { 'Content-Type': 'text/plain' });
            return res.end('no icon');
          }
          res.writeHead(200, { 'Content-Type': 'image/png', 'Cache-Control': 'public, max-age=3600' });
          res.end(data);
        });
      }
    }
    let file = null;
    if (item === 'gregtech:gt.blockmachines') {
      file = 'm' + ((Math.abs(meta) % 8) + 1) + '.png';
    } else if (item.indexOf('gregtech:') === 0) {
      file = 'i' + ((Math.abs(meta) % 4) + 1) + '.png';
    }
    if (file) {
      const p = path.join(__dirname, 'assets', file);
      return fs.readFile(p, (err, data) => {
        if (err) {
          res.writeHead(404, { 'Content-Type': 'text/plain' });
          return res.end('no icon');
        }
        res.writeHead(200, { 'Content-Type': 'image/png', 'Cache-Control': 'public, max-age=3600' });
        res.end(data);
      });
    }
    const letter = ((item.split(':')[1] || '?').replace(/[^a-z0-9]/gi, '').slice(0, 1) || '?').toUpperCase();
    let hash = 0;
    for (let i = 0; i < item.length; i++) hash = (hash * 31 + item.charCodeAt(i)) & 0xffffff;
    const hue = hash % 360;
    const svg =
      '<svg xmlns="http://www.w3.org/2000/svg" width="32" height="32" viewBox="0 0 32 32">' +
      '<rect x="2" y="2" width="28" height="28" rx="6" fill="hsl(' + hue + ',45%,32%)" stroke="hsl(' + hue + ',50%,55%)" stroke-width="1.5"/>' +
      '<text x="16" y="21" font-family="monospace" font-size="14" fill="#e6edf6" text-anchor="middle">' + letter + '</text></svg>';
    res.writeHead(200, { 'Content-Type': 'image/svg+xml', 'Cache-Control': 'public, max-age=3600' });
    return res.end(svg);
  }
  if (url.pathname === '/api/ui') {
    if (req.method === 'POST') {
      let body = '';
      req.on('data', (c) => (body += c));
      req.on('end', () => {
        const form = new URLSearchParams(body);
        ['theme', 'accent', 'bgOpacity', 'bgBlur', 'bgDim'].forEach((k) => {
          if (form.has(k)) UI[k] = k === 'theme' || k === 'accent' ? form.get(k) : Number(form.get(k));
        });
        if (form.has('motion')) UI.motion = form.get('motion') !== '0' && form.get('motion') !== 'false';
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify(uiJson()));
      });
      return;
    }
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify(uiJson()));
    return;
  }
  if (url.pathname === '/api/ui/background') {
    if (req.method === 'GET') {
      if (!BG) { res.writeHead(404); return res.end('none'); }
      res.writeHead(200, { 'Content-Type': BG.type, 'Cache-Control': 'no-store' });
      return res.end(BG.data);
    }
    if (req.method === 'DELETE') {
      BG = null; UI.background = '';
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify(uiJson()));
    }
    const chunks = [];
    req.on('data', (c) => chunks.push(c));
    req.on('end', () => {
      const data = Buffer.concat(chunks);
      const type = data[0] === 0x89 ? 'image/png' : data[0] === 0xff ? 'image/jpeg' : 'image/webp';
      BG = { data, type };
      UI.background = '/api/ui/background?v=' + Date.now();
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify(uiJson()));
    });
    return;
  }
if (url.pathname === '/api/session') {
    const loginMode = process.env.MOCK_LOGIN === '1';
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end(
      JSON.stringify({
        authenticated: !loginMode,
        via: loginMode ? 'none' : 'ip',
        passwordConfigured: loginMode,
        allowLoopback: true,
        allowIps: '',
        remote: '127.0.0.1',
        canControl: true,
      }),
    );
  }
  if (url.pathname === '/api/login' && req.method === 'POST') {
    let body = '';
    req.on('data', (c) => (body += c));
    req.on('end', () => {
      const ok = body.includes('test123') || process.env.MOCK_LOGIN !== '1';
      res.writeHead(ok ? 200 : 401, { 'Content-Type': 'application/json' });
      res.end(ok ? '{"ok":true}' : '{"ok":false,"error":"bad-password"}');
    });
    return;
  }
  if (url.pathname === '/api/logout') {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end('{"ok":true}');
  }

  if (url.pathname.startsWith('/api/')) {
    if (!auth) {
      res.writeHead(401, { 'Content-Type': 'application/json' });
      return res.end('{"error":"unauthorized"}');
    }
    if (url.pathname === '/api/machine') {
    const id = url.searchParams.get('id') || '0:0:64:0';
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end(JSON.stringify({
      id,
      energy: 3.2e6,
      capacity: 6.4e7,
      working: true,
      allowed: true,
      items: [
        { slot: 0, name: '粉碎的铀矿石', count: 16, meta: 0 },
        { slot: 1, name: '小撮铀-235粉', count: 4, meta: 0 },
        { slot: 2, name: '小撮铀-238粉', count: 64, meta: 0 },
      ],
      fluids: [{ tank: 0, fluid: '蒸汽', amount: 12000, capacity: 16000 }],
    }));
  }
  if (url.pathname === '/api/alerts' && req.method === 'POST') {
    mockAlerts.length = 0;
    alertsCleared = true;
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end(JSON.stringify({ ok: true, seq: 0 }));
  }
if (url.pathname === '/api/machines/meta') {
    if (req.method === 'POST') {
      let body = '';
      req.on('data', (c) => (body += c));
      req.on('end', () => {
        const form = new URLSearchParams(body);
        const id = form.get('id');
        if (id) META[id] = { group: form.get('group') || '', note: form.get('note') || '' };
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ groups: Array.from(new Set(Object.values(META).map((v) => v.group).filter(Boolean))), meta: META }));
      });
      return;
    }
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end(JSON.stringify({ groups: Array.from(new Set(Object.values(META).map((v) => v.group).filter(Boolean))), meta: META }));
  }
if (url.pathname === '/api/state') {
      res.writeHead(200, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' });
      return res.end(JSON.stringify(state()));
    }
    if (url.pathname === '/api/health') {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end('{"ok":true}');
    }
    if (url.pathname === '/api/alerts/test' && req.method === 'POST') {
    const base = state();
    const seq = 2 + mockAlerts.length + 1;
    mockAlerts.push({ seq, machine: 'test', name: '测试机器', reason: '电力不足', shutdownId: 'energy_starved', at: Date.now() });
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end(JSON.stringify({ ok: true, seq }));
  }
  if (url.pathname === '/api/network/activate') {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end('{"ok":true}');
    }
    if (url.pathname === '/api/network') {
      const w = Number(url.searchParams.get('window') || 0);
      const base = state();
      base.network.window = w;
      base.network.points = points(w);
      base.network.windowName = ['5m', '1h', '8h', '24h', '7d', '1M', '3M', '1Y'][w] || '5m';
      res.writeHead(200, { 'Content-Type': 'application/json' });
      return res.end(JSON.stringify(base.network));
    }
    if (url.pathname === '/api/machines/control' && req.method === 'POST') {
      let body = '';
      req.on('data', (c) => (body += c));
      req.on('end', () => {
        const start = body.includes('"start"');
        const ids = [...body.matchAll(/(-?\d+:-?\d+:-?\d+:-?\d+)/g)].map((m) => m[1]);
        let ok = 0;
        for (const m of machines) {
          if (!ids.includes(m.id)) continue;
          m.status = start ? 'running' : 'stopped';
          m.enabled = start;
          m.active = start && m.total > 0;
          ok++;
        }
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ action: start ? 'start' : 'stop', ok, total: ids.length, results: [] }));
      });
      return;
    }
  }

  const file = url.pathname === '/' ? '/index.html' : url.pathname;
  const full = path.join(WEB, path.normalize(file).replace(/^(\.\.[/\\])+/, ''));
  fs.readFile(full, (err, data) => {
    if (err) {
      res.writeHead(404, { 'Content-Type': 'text/plain' });
      return res.end('not found');
    }
    res.writeHead(200, { 'Content-Type': TYPES[path.extname(full)] || 'application/octet-stream' });
    res.end(data);
  });
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`mock dashboard on http://127.0.0.1:${PORT}/?token=${TOKEN}#/overview`);
});

