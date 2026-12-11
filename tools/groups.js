/* ---------------------------------------------------------------- machine groups page */

function allGroups() {
  return (S.data && S.data.meta && S.data.meta.groups) || [];
}

function renderGroupsPage(view) {
  const groups = allGroups();
  if (!S.group && groups.length) S.group = groups[0];
  view.innerHTML = `
    <div class="toolbar">
      <select id="grp-select" style="min-width:180px"></select>
      <span class="dim small" id="grp-count"></span>
      <span class="spacer grow"></span>
      <button class="btn sm" id="grp-start">组内全部启动</button>
      <button class="btn sm danger" id="grp-stop">组内全部停止</button>
    </div>
    <div id="grp-body"></div>`;

  const sel = document.getElementById('grp-select');
  sel.innerHTML = groups.length
    ? groups.map((g) => `<option value="${esc(g)}" ${g === S.group ? 'selected' : ''}>${esc(g)}</option>`).join('')
    : '<option value="">（还没有分组）</option>';
  sel.addEventListener('change', () => {
    S.group = sel.value;
    S.animNext = true;
    renderGroupsPage(view);
  });

  const host = document.getElementById('grp-body');
  const ids = (S.data.machines || []).filter((m) => groupOf(m.id) === S.group);
  if (!groups.length) {
    host.innerHTML = `<div class="empty-state"><b>还没有分组</b>去「总览」点机器卡片右下角的「+ 分组」创建第一个分组。</div>`;
  } else if (!ids.length) {
    host.innerHTML = `<div class="empty-state"><b>「${esc(S.group)}」里还没有机器</b>在总览页点卡片右下角的分组按钮把机器加进来。</div>`;
  } else {
    host.innerHTML = `<div class="m-cards anim">${ids.map(machineCard).join('')}</div>`;
  }
  document.getElementById('grp-count').textContent = `${ids.length} 台机器`;

  document.getElementById('grp-start').addEventListener('click', () => groupControl(true));
  document.getElementById('grp-stop').addEventListener('click', () => groupControl(false));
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
  const groupBtn = t.closest('[data-group-for]');
  if (groupBtn) {
    openGroupDialog(groupBtn.getAttribute('data-group-for'));
    return;
  }
  const sub = t.closest('[data-sub]');
  if (sub) {
    S.sub = sub.getAttribute('data-sub');
    S.animNext = true;
    renderPage();
  }
});
