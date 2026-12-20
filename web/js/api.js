// EcoChallenge Web API client (Fetch)
const API_BASE = window.ECO_API_BASE || 'http://localhost:8080';
let TOKEN = localStorage.getItem('eco_token') || null;

async function api(path, options = {}) {
  const headers = Object.assign({}, options.headers || {});
  if (TOKEN) headers['Authorization'] = 'Bearer ' + TOKEN;
  if (options.body && typeof options.body !== 'string') {
    headers['Content-Type'] = 'application/json';
    options.body = JSON.stringify(options.body);
  }
  const res = await fetch(API_BASE + path, Object.assign({}, options, { headers }));
  let data = null;
  const text = await res.text();
  if (text) { try { data = JSON.parse(text); } catch (e) { data = text; } }
  if (!res.ok) {
    const msg = (data && data.message) ? data.message : ('HTTP ' + res.status);
    const err = new Error(msg); err.status = res.status; throw err;
  }
  return data;
}

function setToken(t) { TOKEN = t; if (t) localStorage.setItem('eco_token', t); else localStorage.removeItem('eco_token'); }
function currentUser() { try { return JSON.parse(localStorage.getItem('eco_user') || 'null'); } catch(e) { return null; } }
function setUser(u) { localStorage.setItem('eco_user', JSON.stringify(u)); }
function clearAuth() { setToken(null); localStorage.removeItem('eco_user'); }
function isAdmin() { const u = currentUser(); return !!(u && u.roles && (u.roles.includes('ADMIN') || u.roles.includes('MODERATOR'))); }
