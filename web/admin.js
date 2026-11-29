/* 管理员 - 房态总览（查看状态） */

var grid = document.getElementById('grid');
function trace(s) {
  grid.innerHTML += '<div style="padding:3px;color:#555;font-size:13px;border-bottom:1px dashed #eee;">' + s + '</div>';
}

trace('① admin.js 已执行');

if (!requireAdmin()) {
  trace('② 未登录 → 正在跳转登录页');
} else {
  trace('② 管理员已登录');
  load().catch(function (e) { trace('✗ 加载失败：' + e.message); });
}

async function load() {
  trace('③ 正在请求 /api/rooms …');
  const rooms = await api('/api/rooms', null, true);
  trace('④ 收到 ' + rooms.length + ' 间房');
  grid.innerHTML = '';
  for (const r of rooms) {
    const key = colorKeyOf(r);
    const badges = [];
    if (r.dnd === 1) badges.push('<span class="badge badge-dnd">免打扰</span>');
    if (key === 'DIRTY') badges.push('<span class="badge badge-dirty">待清洁</span>');

    const card = document.createElement('div');
    card.className = 'room ' + key.toLowerCase();
    let guestLine = '';
    if (key === 'RESERVED') {
      guestLine = '<div class="room-guest">' + (r.bookChannel ? r.bookChannel + ' · ' : '') + (r.bookGuestName || '') + '</div>';
    } else if (r.guestName) {
      guestLine = '<div class="room-guest">' + r.guestName + '</div>';
    }
    card.innerHTML =
      '<div class="badges">' + badges.join('') + '</div>' +
      '<div class="room-no">' + r.roomNo + '</div>' +
      '<div class="room-state">' + STATE_TEXT[key] + '</div>' +
      '<div class="room-info">' + r.typeName + ' · ¥' + Number(r.basePrice).toFixed(0) + '</div>' +
      guestLine;
    card.onclick = () => onClick(r, key);
    grid.appendChild(card);
  }
}

function onClick(r, key) {
  if (r.maintenance === 1) { toast('该房间维修中'); return; }
  if (key === 'DIRTY') {
    if (confirm('房间 ' + r.roomNo + ' 待清洁，确认已完成保洁？')) {
      api('/api/room/clean', { roomId: r.id }, true)
        .then(() => { toast(r.roomNo + ' 已标记为已清洁'); load(); })
        .catch(e => handleErr(e));
    }
    return;
  }
  if (key === 'OCCUPIED') {
    toast(r.roomNo + ' 在住：' + r.guestName + '，预离 ' + (r.expectedCheckOut || '-') + '（退房请到「办理退房」）');
    return;
  }
  if (key === 'RESERVED') {
    location.href = 'admin_checkin.html?room=' + r.id;
    return;
  }
  if (key === 'CLEAN') {
    location.href = 'admin_checkin.html?room=' + r.id;
    return;
  }
  toast(r.roomNo + ' · ' + STATE_TEXT[key]);
}

document.getElementById('btnRefresh').addEventListener('click', () => load().catch(e => trace('✗ 刷新失败：' + e.message)));
setInterval(() => load().catch(() => {}), 2000);
