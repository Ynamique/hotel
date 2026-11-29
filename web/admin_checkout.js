/* 管理员 - 办理退房 */

(function () {
  if (!requireAdmin()) return;

const list = document.getElementById('list');

async function load() {
  const rooms = await api('/api/rooms', null, true);
  const inhouse = rooms.filter(r => r.status === 'OCCUPIED');
  if (!inhouse.length) { list.innerHTML = '<div class="empty">当前没有在住房间</div>'; return; }
  list.innerHTML =
    '<table><thead><tr><th>房号</th><th>客人</th><th>房型</th><th>预离时间</th><th>操作</th></tr></thead><tbody>' +
    inhouse.map(r =>
      '<tr><td>' + r.roomNo + '</td><td>' + r.guestName + '</td><td>' + r.typeName + '</td>' +
      '<td>' + (r.expectedCheckOut || '-') + '</td>' +
      '<td><button class="danger small" data-id="' + r.checkinId + '" data-room="' + r.roomNo + '">退房结算</button></td></tr>'
    ).join('') + '</tbody></table>';
  list.querySelectorAll('button[data-id]').forEach(b => b.addEventListener('click', () => doCheckout(b)));
}

async function doCheckout(btn) {
  const id = btn.getAttribute('data-id');
  const room = btn.getAttribute('data-room');
  if (!confirm('确认为房间 ' + room + ' 办理退房结算？')) return;
  try {
    const data = await api('/api/checkout', { checkinId: id }, true);
    toast('退房成功 ' + data.roomNo + '：' + data.nights + ' 晚，应收 ¥' + Number(data.total).toFixed(2));
    load();
  } catch (e) { handleErr(e); }
}

load().catch(e => handleErr(e));
setInterval(() => load().catch(() => {}), 2000);
})();
