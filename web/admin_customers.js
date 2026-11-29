/* 管理员 - 客户信息查看 */

(function () {
  if (!requireAdmin()) return;

const list = document.getElementById('list');

async function load() {
  const customers = await api('/api/customers', null, true);
  if (!customers.length) { list.innerHTML = '<div class="empty">当前没有在店客户</div>'; return; }
  list.innerHTML =
    '<table><thead><tr><th>姓名</th><th>性别</th><th>电话</th><th>身份证号</th><th>房间号</th><th>状态</th><th>入住/预抵</th><th>预离</th></tr></thead><tbody>' +
    customers.map(c =>
      '<tr>' +
        '<td>' + c.name + '</td>' +
        '<td>' + c.gender + '</td>' +
        '<td>' + c.phone + '</td>' +
        '<td>' + c.idCard + '</td>' +
        '<td>' + c.roomNo + '</td>' +
        '<td>' + (c.source === '在住' ? '<span class="status">在住</span>' : '<span class="status reserved">已预订</span>') + '</td>' +
        '<td>' + (c.startTime || '-') + '</td>' +
        '<td>' + (c.endTime || '-') + '</td>' +
      '</tr>'
    ).join('') + '</tbody></table>';
}

document.getElementById('btnRefresh').addEventListener('click', () => load().catch(e => handleErr(e)));
load().catch(e => handleErr(e));
setInterval(() => load().catch(() => {}), 2000); // 实时同步
})();
