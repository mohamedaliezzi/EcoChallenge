// Client HTTP unique : jeton, renouvellement de session, erreurs en français.
// Les jetons restent dans l'onglet (sessionStorage) et disparaissent à sa fermeture.
(function () {
  const BASE = window.ECO_API_BASE;
  const KEY = 'eco_admin_session';
  let session = read();
  let refreshing = null;

  // Anciennes versions : le jeton était conservé dans localStorage.
  localStorage.removeItem('eco_token');
  localStorage.removeItem('eco_user');

  function read() { try { return JSON.parse(sessionStorage.getItem(KEY)); } catch (e) { return null; } }
  function save(auth) {
    session = { token: auth.token, refreshToken: auth.refreshToken, user: auth.user };
    sessionStorage.setItem(KEY, JSON.stringify(session));
  }
  function clear() { session = null; sessionStorage.removeItem(KEY); }

  const MESSAGES = {
    'Invalid email or password': 'Adresse e-mail ou mot de passe incorrect.',
    'Authentication required': 'Votre session a expiré. Reconnectez-vous.',
    'Access denied': 'Votre rôle ne permet pas cette action.',
    'Participation is not pending': 'Cette participation a déjà été traitée.',
    'Category is in use and cannot be deleted': 'Cette catégorie contient des défis : déplacez-les avant de la supprimer.',
    'Reward already redeemed: deactivate it instead': 'Cette récompense a déjà été échangée : désactivez-la plutôt que de la supprimer.',
    'endDate must be >= startDate': 'La date de fin doit suivre la date de début.',
    'endDate must be on or after startDate': 'La date de fin doit suivre la date de début.',
    'availableUntil must be on or after availableFrom': 'La fin de disponibilité doit suivre le début.',
    'You cannot disable your own account': 'Vous ne pouvez pas désactiver votre propre compte.',
    'Mission code already in use': 'Ce code de mission est déjà utilisé.',
    'Old password is incorrect': 'Le mot de passe actuel est incorrect.',
    'New password must be different': 'Le nouveau mot de passe doit être différent de l’ancien.',
    'File too large (max 5MB)': 'Fichier trop lourd : 5 Mo au maximum.',
    'File not found': 'Ce fichier est introuvable sur le serveur.',
    'Data conflict': 'Cette valeur existe déjà ou est encore utilisée ailleurs.',
    'Too many attempts': 'Trop de tentatives. Patientez une minute.',
    'Internal server error': 'Le serveur a rencontré une erreur. Consultez le journal du backend.'
  };
  function fail(status, message) {
    const err = new Error(MESSAGES[message] || message || 'Erreur ' + status);
    err.status = status;
    return err;
  }

  async function send(path, options) {
    const headers = {};
    let body = options.body;
    if (body !== undefined && !(body instanceof FormData)) {
      headers['Content-Type'] = 'application/json';
      body = JSON.stringify(body);
    }
    if (session) headers.Authorization = 'Bearer ' + session.token;
    try {
      return await fetch(BASE + path, { method: options.method || 'GET', headers, body });
    } catch (e) {
      const err = fail(0, 'Serveur injoignable à l’adresse ' + BASE + '. Vérifiez que le backend est démarré.');
      err.offline = true;
      throw err;
    }
  }

  /** Un seul renouvellement à la fois, partagé par toutes les requêtes en attente. */
  function refresh() {
    if (!refreshing) {
      refreshing = fetch(BASE + '/api/v1/auth/refresh', {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ refreshToken: session.refreshToken })
      }).then(async r => { if (!r.ok) throw fail(r.status); save(await r.json()); })
        .finally(() => { refreshing = null; });
    }
    return refreshing;
  }

  async function request(path, options = {}) {
    let res = await send(path, options);
    if (res.status === 401 && session && session.refreshToken && !options.noRefresh) {
      try { await refresh(); res = await send(path, options); } catch (e) { /* traité ci-dessous */ }
    }
    if (res.ok) return res;
    let message = '';
    try { message = (await res.json()).message; } catch (e) { /* réponse sans JSON */ }
    const err = fail(res.status, message);
    if (res.status === 401 && session && !options.noRefresh) {
      clear();
      window.dispatchEvent(new CustomEvent('session-expired'));
    }
    throw err;
  }

  async function json(path, options) {
    const text = await (await request(path, options)).text();
    return text ? JSON.parse(text) : null;
  }
  function query(params) {
    const p = new URLSearchParams();
    Object.entries(params || {}).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') p.set(k, v); });
    const s = p.toString();
    return s ? '?' + s : '';
  }

  window.Api = {
    base: BASE,
    get: (path, params) => json(path + query(params)),
    post: (path, body) => json(path, { method: 'POST', body }),
    put: (path, body) => json(path, { method: 'PUT', body }),
    patch: (path, body) => json(path, { method: 'PATCH', body }),
    del: path => json(path, { method: 'DELETE' }),
    /** Fichier protégé : le jeton passe dans l'en-tête, jamais dans l'adresse. */
    blob: async path => (await request(path)).blob(),
    async login(email, password) {
      const auth = await json('/api/v1/auth/login', { method: 'POST', body: { email, password }, noRefresh: true });
      const roles = auth.user.roles || [];
      if (!roles.includes('ADMIN') && !roles.includes('MODERATOR')) {
        throw fail(403, 'Ce compte n’a pas accès à l’administration. Utilisez l’application mobile.');
      }
      save(auth);
      return auth.user;
    },
    async logout() {
      try { await request('/api/v1/auth/logout', { method: 'POST', noRefresh: true }); } catch (e) { /* session déjà close */ }
      clear();
    },
    clear,
    user: () => session && session.user,
    isAdmin: () => !!(session && session.user.roles.includes('ADMIN'))
  };
})();
