// Démarrage, navigation par rôle, thème et session.
(function () {
  const { html, ico, mount } = UI;
  const root = document.getElementById('app');
  const NAV = [
    { items: [['dashboard', 'Tableau de bord', 'layout-dashboard'], ['moderation', 'Modération', 'shield-check'], ['analytics', 'Analyses', 'chart-line']] },
    { title: 'Contenu', items: [['challenges', 'Défis', 'target'], ['categories', 'Catégories', 'tags'], ['rewards', 'Récompenses', 'gift', true]] },
    { title: 'Communauté', items: [['users', 'Utilisateurs', 'users', true], ['teams', 'Équipes', 'users-round', true], ['notifications', 'Notifications', 'bell', true]] },
    { title: 'Système', items: [['audit', 'Audit et sécurité', 'scroll-text'], ['settings', 'Paramètres', 'settings']] }
  ];
  const allowed = item => !item[3] || Api.isAdmin();
  let page = null;

  const theme = () => document.documentElement.dataset.theme;
  function setTheme(t) {
    document.documentElement.dataset.theme = t;
    localStorage.setItem('eco_theme', t);
    const b = document.querySelector('[data-theme-toggle]');
    if (b) { b.innerHTML = icon(t === 'dark' ? 'sun' : 'moon'); b.setAttribute('aria-label', t === 'dark' ? 'Passer en mode clair' : 'Passer en mode sombre'); }
  }

  function login(message) {
    document.title = 'Connexion, EcoChallenge Admin';
    mount(root, html`<main class="login"><div class="login-art"><canvas data-contours="EcoChallenge administration" data-focus=".55,.5"></canvas><div><p class="brand"><svg viewBox="0 0 24 24" aria-hidden="true"><use href="#logo"/></svg>EcoChallenge</p><h1>Chaque preuve mérite un regard.</h1><p>Modérez les actions, publiez les défis et suivez ce que la communauté accomplit.</p></div></div>
      <form class="login-form"><h2>Connexion à l’administration</h2>${message ? html`<p class="notice">${message}</p>` : ''}${UI.field({ name: 'email', label: 'Adresse e-mail', type: 'email', required: true, autocomplete: 'username' })}${UI.field({ name: 'password', label: 'Mot de passe', type: 'password', required: true, autocomplete: 'current-password' })}<p class="form-error" role="alert" hidden></p><button class="btn" type="submit">Se connecter</button><p class="muted">Réservé aux modérateurs et aux administrateurs. Les participants utilisent l’application mobile.</p></form></main>`);
    UI.onSubmit(root.querySelector('form'), async v => { await Api.login(v.email, v.password); shell(); });
  }

  function shell() {
    const u = Api.user();
    mount(root, html`<a class="skip" href="#main">Aller au contenu</a><aside class="sidebar" id="sidebar"><a class="brand" href="#dashboard"><svg viewBox="0 0 24 24" aria-hidden="true"><use href="#logo"/></svg>EcoChallenge</a>
        <nav aria-label="Navigation principale">${NAV.map(g => { const items = g.items.filter(allowed); return items.length ? html`${g.title ? html`<h2>${g.title}</h2>` : ''}<ul>${items.map(([k, l, i]) => html`<li><a href="#${k}" data-nav="${k}">${ico(i)}<span>${l}</span>${k === 'moderation' ? html`<b class="pill" data-pending hidden></b>` : ''}</a></li>`)}</ul>` : ''; })}</nav></aside>
      <div class="scrim" data-menu-close></div>
      <div class="frame"><header class="topbar"><button type="button" class="icon-btn menu" data-menu aria-label="Ouvrir le menu" aria-controls="sidebar" aria-expanded="false">${ico('menu')}</button><h1 id="title" tabindex="-1"></h1><div class="page-actions" id="page-actions"></div>
        <button type="button" class="icon-btn" data-theme-toggle></button><button type="button" class="icon-btn bell" data-bell aria-label="Mes notifications">${ico('bell')}<b class="pill" data-unread hidden></b></button>
        <div class="me"><button type="button" data-me aria-expanded="false" aria-haspopup="true"><span class="avatar">${UI.initials(u.fullName)}</span><span class="me-name">${u.fullName}<small>${UI.ROLES[UI.mainRole(u.roles)]}</small></span></button><div class="menu-pop" hidden><a href="#settings">${ico('user')}Mon compte</a><button type="button" data-logout>${ico('log-out')}Se déconnecter</button></div></div></header>
        <main id="main" tabindex="-1"></main></div>`);
    setTheme(theme());
    root.querySelector('.skip').onclick = e => { e.preventDefault(); document.getElementById('main').focus(); };
    root.querySelector('[data-theme-toggle]').onclick = () => setTheme(theme() === 'dark' ? 'light' : 'dark');
    root.querySelector('[data-menu]').onclick = () => menu(true);
    root.querySelector('[data-menu-close]').onclick = () => menu(false);
    root.querySelector('[data-bell]').onclick = inbox;
    root.querySelector('[data-logout]').onclick = async () => { await Api.logout(); start(); };
    const me = root.querySelector('[data-me]');
    me.onclick = () => pop(me.getAttribute('aria-expanded') !== 'true');
    route();
    counters();
  }
  const pop = open => { const b = root.querySelector('[data-me]'); if (!b) return; b.setAttribute('aria-expanded', open); b.nextElementSibling.hidden = !open; };
  function menu(open) {
    root.classList.toggle('menu-open', open);
    const b = root.querySelector('[data-menu]');
    b.setAttribute('aria-expanded', open);
    (open ? root.querySelector('.sidebar a') : b).focus();
  }
  function badge(sel, n) { const b = root.querySelector(sel); if (b) { b.hidden = !n; b.textContent = n > 99 ? '99+' : n; } }
  async function counters() {
    try {
      const [queue, unread] = await Promise.all([Api.get('/api/v1/admin/moderation/search', { status: 'PENDING', size: 1 }), Api.get('/api/v1/notifications/unread-count')]);
      badge('[data-pending]', queue.totalElements); badge('[data-unread]', unread.count);
    } catch (e) { /* les compteurs sont secondaires */ }
  }

  function inbox() {
    const d = UI.drawer('Mes notifications', html`<div data-b></div>`), b = d.querySelector('[data-b]');
    UI.load(b, () => Api.get('/api/v1/notifications', { size: 30, sort: 'createdAt,desc' }), r => {
      mount(b, r.content.length ? html`<ul class="feed">${r.content.map(n => html`<li class="${n.read ? '' : 'unread'}"><span class="cat">${ico('bell')}</span><div><strong>${n.title}</strong><p>${n.message}</p><small>${UI.ago(n.createdAt)}</small></div></li>`)}</ul>` : UI.empty('Aucune notification', 'Les annonces et décisions vous concernant s’afficheront ici.'));
      Promise.all(r.content.filter(n => !n.read).map(n => Api.patch('/api/v1/notifications/' + n.id + '/read'))).then(counters).catch(() => {});
    }, 4);
  }

  async function route() {
    if (!Api.user()) return;
    const [name, qs] = location.hash.slice(1).split('?');
    const known = NAV.flatMap(g => g.items).find(i => i[0] === name && allowed(i));
    const key = known ? name : 'dashboard';
    if (page && page.leave) page.leave();
    page = Pages[key];
    root.classList.remove('menu-open');
    root.querySelector('[data-menu]').setAttribute('aria-expanded', 'false');
    pop(false);
    document.querySelectorAll('dialog[open]').forEach(d => d.close());
    root.querySelectorAll('[data-nav]').forEach(a => { if (a.dataset.nav === key) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current'); });
    document.title = page.title + ', EcoChallenge Admin';
    document.getElementById('title').textContent = page.title;
    mount(document.getElementById('page-actions'), page.actions ? page.actions() : '');
    const old = document.getElementById('main');
    const main = old.cloneNode(false);
    old.replaceWith(main);
    const view = document.createElement('div');
    view.className = 'view';
    main.append(view);
    window.scrollTo(0, 0);
    try { await page.render(view, Object.fromEntries(new URLSearchParams(qs || ''))); }
    catch (err) { if (err.status !== 401) UI.load(view, () => Promise.reject(err), () => {}); }
  }

  function start(message) {
    if (page && page.leave) page.leave();
    page = null;
    document.querySelectorAll('dialog[open]').forEach(d => d.close());
    if (Api.user()) shell(); else login(typeof message === 'string' ? message : '');
  }

  window.App = { start, theme, setTheme, setPending: n => badge('[data-pending]', n) };
  window.addEventListener('hashchange', route);
  window.addEventListener('session-expired', () => start('Votre session a expiré. Reconnectez-vous.'));
  document.addEventListener('click', e => { if (!e.target.closest('.me')) pop(false); });
  document.addEventListener('keydown', e => { if (e.key === 'Escape') { pop(false); if (root.classList.contains('menu-open')) menu(false); } });
  start();
})();
