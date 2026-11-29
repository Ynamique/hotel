/* 管理员 - 管理员信箱（客房服务请求） */

(function () {
  if (!requireAdmin()) return;

const list = document.getElementById('list');
const TYPE_TEXT = { CLEAN: '打扫', DELIVERY: '送物' };

async function load() {
  const reqs = await api('/api/service/list', null, true);
  if (!reqs.length) { list.innerHTML = '<div class="empty">暂无服务请求</div>'; return; }
  list.innerHTML = reqs.map(s =>
    '<div class="req">' +
      '<span class="type ' + s.type.toLowerCase() + '">' + (TYPE_TEXT[s.type] || s.type) + '</span>' +
      '<div class="info">' +
        '<div class="room">' + s.roomNo + (s.content ? ' · ' + s.content : '') + '</div>' +
        '<div class="meta">' + s.createdAt + '</div>' +
      '</div>' +
      '<button class="primary small" data-id="' + s.id + '" data-act="complete">完成</button>' +
      '<button class="danger small" data-id="' + s.id + '" data-act="delete">删除</button>' +
    '</div>'
  ).join('');
  list.querySelectorAll('button[data-id]').forEach(b => b.addEventListener('click', () => act(b)));
}

async function act(btn) {
  const id = btn.getAttribute('data-id');
  const act = btn.getAttribute('data-act');
  if (act === 'delete') {
    if (!confirm('确认删除该服务请求？')) return;
  } else {
    if (!confirm('确认该服务已完成？完成后将自动清理。')) return;
  }
  try {
    await api('/api/service/' + act, { id }, true);
    toast(act === 'delete' ? '已删除' : '已完成');
    load();
  } catch (e) { handleErr(e); }
}

load().catch(e => handleErr(e));
setInterval(() => load().catch(() => {}), 2000); // 实时刷新
})();
