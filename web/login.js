/* 登录：管理员 / 住客 按账号分流 */

const btn = document.getElementById('btnLogin');
const username = document.getElementById('username');
const password = document.getElementById('password');

btn.addEventListener('click', doLogin);
password.addEventListener('keydown', e => { if (e.key === 'Enter') doLogin(); });

async function doLogin() {
  const u = username.value.trim();
  const p = password.value;
  if (!u || !p) { toast('请输入用户名和密码'); return; }
  try {
    const data = await api('/api/login', { username: u, password: p });
    setSession(data.token, data.name, data.role);
    location.href = data.role === 'ADMIN' ? 'admin.html' : 'guest.html';
  } catch (e) {
    toast(e.message);
  }
}
