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
