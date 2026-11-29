/* 管理员 - 房间预定 */

(function () {
  if (!requireAdmin()) return;

const roomSelect = document.getElementById('roomId');

function localInput(d) {
  const p = n => String(n).padStart(2, '0');
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + 'T' + p(d.getHours()) + ':' + p(d.getMinutes());
}

async function loadRooms(preselect) {
  const rooms = await api('/api/rooms', null, true);
  const free = rooms.filter(r => r.status === 'FREE' && r.cleanStatus === 'CLEAN' && r.maintenance === 0);
  roomSelect.innerHTML = free.length
    ? free.map(r => '<option value="' + r.id + '">' + r.roomNo + '（' + r.typeName + ' ¥' + Number(r.basePrice).toFixed(0) + '/晚）</option>').join('')
    : '<option value="">暂无可预订房</option>';
  if (preselect) roomSelect.value = preselect;
}

document.getElementById('checkInDate').value = localInput(new Date(Date.now() + 86400000));
document.getElementById('expectedOut').value = localInput(new Date(Date.now() + 2 * 86400000));

document.getElementById('btnSubmit').addEventListener('click', async () => {
  const roomId = roomSelect.value;
  const channel = document.getElementById('channel').value;
  const name = document.getElementById('name').value.trim();
  const idCard = document.getElementById('idCard').value.trim();
  const phone = document.getElementById('phone').value.trim();
  const gender = document.getElementById('gender').value;
  const checkInDate = document.getElementById('checkInDate').value.replace('T', ' ');
  const expectedOut = document.getElementById('expectedOut').value.replace('T', ' ');
  if (!roomId) { toast('请选择房间'); return; }
  if (!name || !idCard || !phone || !checkInDate || !expectedOut) { toast('请填写完整信息'); return; }
  try {
    const data = await api('/api/booking', { roomId, channel, name, idCard, phone, gender, checkInDate, expectedOut }, true);
    toast('预订成功 ' + data.roomNo + ' · ' + data.guest + '（渠道：' + data.channel + '）');
    ['name', 'idCard', 'phone'].forEach(id => document.getElementById(id).value = '');
    loadRooms();
  } catch (e) { handleErr(e); }
});

loadRooms().catch(e => handleErr(e));
})();
