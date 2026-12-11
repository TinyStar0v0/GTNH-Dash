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
