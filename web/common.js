/* 公共工具：登录态(含角色)、API 请求、toast */

const TOKEN_KEY = 'hotel_token';
const NAME_KEY = 'hotel_name';
const ROLE_KEY = 'hotel_role';

function getToken() { return localStorage.getItem(TOKEN_KEY) || ''; }
function setSession(token, name, role) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(NAME_KEY, name);
  localStorage.setItem(ROLE_KEY, role);
}
function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(NAME_KEY);
  localStorage.removeItem(ROLE_KEY);
}
function getUserName() { return localStorage.getItem(NAME_KEY) || ''; }
function getRole() { return localStorage.getItem(ROLE_KEY) || ''; }

// 清理旧版本遗留的登录态（有 token 但无角色，会导致跳转循环）
if (getToken() && !getRole()) {
  clearSession();
}

/* 统一请求：body 存在走 POST，needAuth 带 X-Token */
async function api(path, body, needAuth) {
  const opts = { method: body ? 'POST' : 'GET' };
  const headers = {};
  if (needAuth) headers['X-Token'] = getToken();
  if (body) headers['Content-Type'] = 'application/x-www-form-urlencoded';
  if (Object.keys(headers).length) opts.headers = headers;
  if (body) opts.body = new URLSearchParams(body).toString();

  const res = await fetch(path, opts);
  const json = await res.json();
  if (json.code !== 0) {
    const err = new Error(json.msg || '操作失败');
    err.needLogin = json.msg === '请先登录';
    throw err;
  }
  return json.data;
}

function requireAdmin() {
  if (!getToken() || getRole() !== 'ADMIN') { location.href = 'index.html'; return false; }
  return true;
}
function requireGuest() {
  if (!getToken() || getRole() !== 'GUEST') { location.href = 'index.html'; return false; }
  return true;
}

function doLogout() {
  api('/api/logout', null, true).catch(() => {});
  clearSession();
  location.href = 'index.html';
}

function handleErr(e, msg) {
  if (e.needLogin) { location.href = 'index.html'; return; }
  toast(msg || e.message);
}

/* 侧边栏下拉切换 */
function toggleSub(a) {
  const sub = a.nextElementSibling;
  if (!sub) return;
  const show = sub.style.display !== 'block';
  sub.style.display = show ? 'block' : 'none';
  a.classList.toggle('open', show);
}

function toast(msg) {
  let el = document.getElementById('toast');
  if (!el) {
    el = document.createElement('div');
    el.id = 'toast'; el.className = 'toast';
    document.body.appendChild(el);
  }
  el.textContent = msg;
  el.classList.add('show');
  clearTimeout(el._t);
  el._t = setTimeout(() => el.classList.remove('show'), 2200);
}

function colorKeyOf(r) {
  if (r.maintenance === 1) return 'MAINTENANCE';
  if (r.status === 'OCCUPIED') return 'OCCUPIED';
  if (r.status === 'RESERVED') return 'RESERVED';
  if (r.cleanStatus === 'DIRTY' || r.cleanStatus === 'CLEANING') return 'DIRTY';
  return 'CLEAN';
}

const STATE_TEXT = { CLEAN: '可售', OCCUPIED: '在住', DIRTY: '待清洁', CLEANING: '清洁中', MAINTENANCE: '维修', RESERVED: '已预订' };

// 填充静态侧边栏里的用户名
(function () {
  const el = document.getElementById('sideUser');
  if (el) el.textContent = getUserName();
})();
