/* 管理员 - 入住办理 */

(function () {
  if (!requireAdmin()) return;

const roomSelect = document.getElementById('roomId');
let roomMap = {};

function localInput(d) {
  const p = n => String(n).padStart(2, '0');
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + 'T' + p(d.getHours()) + ':' + p(d.getMinutes());
}

async function loadRooms(preselect) {
  const rooms = await api('/api/rooms', null, true);
  roomMap = {};
  rooms.forEach(r => roomMap[r.id] = r);
  const available = rooms.filter(r => r.maintenance === 0 && r.cleanStatus === 'CLEAN' && (r.status === 'FREE' || r.status === 'RESERVED'));
  roomSelect.innerHTML = available.length
    ? available.map(r => r.status === 'RESERVED'
        ? '<option value="' + r.id + '">' + r.roomNo + '（已预订 · ' + (r.bookChannel || '') + ' · ' + (r.bookGuestName || '') + '）</option>'
        : '<option value="' + r.id + '">' + r.roomNo + '（' + r.typeName + ' ¥' + Number(r.basePrice).toFixed(0) + '/晚）</option>'
      ).join('')
    : '<option value="">暂无可入住房</option>';
  if (preselect) roomSelect.value = preselect;
  fillGuestFromReserved();
}

function fillGuestFromReserved() {
  const r = roomMap[roomSelect.value];
  if (r && r.status === 'RESERVED') {
    document.getElementById('name').value = r.bookGuestName || '';
    document.getElementById('idCard').value = r.bookIdCard || '';
    document.getElementById('phone').value = r.bookPhone || '';
    if (r.bookExpectedCheckOut) document.getElementById('expectedOut').value = r.bookExpectedCheckOut.replace(' ', 'T');
  } else {
    ['name', 'idCard', 'phone'].forEach(id => document.getElementById(id).value = '');
    document.getElementById('expectedOut').value = localInput(new Date(Date.now() + 86400000));
  }
}

roomSelect.addEventListener('change', fillGuestFromReserved);

document.getElementById('btnSubmit').addEventListener('click', async () => {
  const roomId = roomSelect.value;
  const name = document.getElementById('name').value.trim();
  const idCard = document.getElementById('idCard').value.trim();
  const phone = document.getElementById('phone').value.trim();
  const gender = document.getElementById('gender').value;
  const expectedOut = document.getElementById('expectedOut').value.replace('T', ' ');
  if (!roomId) { toast('请选择房间'); return; }
  if (!name || !idCard || !phone || !expectedOut) { toast('请填写完整信息'); return; }
  try {
    const data = await api('/api/checkin', { roomId, name, idCard, phone, gender, expectedOut }, true);
    toast('入住成功 ' + data.roomNo + ' · ' + data.guest);
    loadRooms();
  } catch (e) { handleErr(e); }
});

// 读取 ?room= 参数（从房态图点空闲/已预订房跳转过来）
const params = new URLSearchParams(location.search);
loadRooms(params.get('room')).catch(e => handleErr(e));
})();
