/* 住客端：查看自己的房间 + 客房服务 */

(function () {
  if (!requireGuest()) return;

const $ = id => document.getElementById(id);
let room = null;

async function load() {
  room = await api('/api/myroom', null, true);
  $('gGuest').textContent = room.guestName;
  $('gRoomMeta').textContent = room.roomNo + ' · ' + room.typeName + ' · 预离 ' + room.expectedCheckOut;
  $('roomInfo').innerHTML =
    '<div class="info-row"><span>房号</span><b>' + room.roomNo + '</b></div>' +
    '<div class="info-row"><span>房型</span><b>' + room.typeName + '</b></div>' +
    '<div class="info-row"><span>门市价</span><b>¥' + Number(room.basePrice).toFixed(2) + ' / 晚</b></div>' +
    '<div class="info-row"><span>入住时间</span><b>' + room.checkInTime + '</b></div>' +
    '<div class="info-row"><span>预离时间</span><b>' + room.expectedCheckOut + '</b></div>' +
    '<div class="info-row"><span>免打扰</span><b>' + (room.dnd === 1 ? '已开启' : '未开启') + '</b></div>';
  updateDnd();
}

function updateDnd() {
  $('btnDnd').textContent = room && room.dnd === 1 ? '免打扰：开（点击关闭）' : '免打扰：关（点击开启）';
}

$('btnClean').addEventListener('click', async () => {
  try { await api('/api/service/request', { type: 'CLEAN' }, true); toast('已申请客房打扫'); }
  catch (e) { handleErr(e); }
});

$('btnDnd').addEventListener('click', async () => {
  const dnd = room.dnd === 1 ? 0 : 1;
  try { await api('/api/room/dnd', { dnd }, true); toast(dnd === 1 ? '已开启免打扰' : '已关闭免打扰'); load(); }
  catch (e) { handleErr(e); }
});

$('btnDelivery').addEventListener('click', async () => {
  const content = $('svContent').value.trim();
  if (!content) { toast('请填写送物内容'); return; }
  try { await api('/api/service/request', { type: 'DELIVERY', content }, true); toast('已申请送物'); $('svContent').value = ''; }
  catch (e) { handleErr(e); }
});

load().catch(e => handleErr(e));
})();
