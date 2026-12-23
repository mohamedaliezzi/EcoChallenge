// Site public EcoChallenge : données agrégées de l'API, formulaires et espace personnel.
(function () {
  const API = window.ECO_API_BASE + '/api/v1';
  const KEY = 'eco_site_session';
  const page = document.body.dataset.page;
  const $ = (s, root) => (root || document).querySelector(s);

  /* --- Gabarits : toute valeur est échappée, sauf un autre gabarit --- */
  const ENT = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
  function Raw(s) { this.s = s; }
  const out = v => Array.isArray(v) ? v.map(out).join('') : v instanceof Raw ? v.s : v == null || v === false ? '' : String(v).replace(/[&<>"']/g, c => ENT[c]);
  const html = (parts, ...values) => new Raw(parts.reduce((s, p, i) => s + out(values[i - 1]) + p));
  const ico = name => new Raw(icon(name));
  const catIco = key => new Raw(categoryIcon(key));
  const put = (el, tpl) => { el.innerHTML = out(tpl); drawContours(el); };

  const num = n => new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 2 }).format(Number(n || 0));
  const count = (n, one, many) => num(n) + ' ' + (n >= 2 ? many || one + 's' : one);
  const toDate = s => { const t = String(s); return new Date(t.length === 10 ? t + 'T00:00:00' : t.replace(' ', 'T')); };
  const date = s => toDate(s).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' });
  const unit = (u, total) => (total ? String(u).split('/')[0] : String(u)).replace('kgCO2e', 'kg CO₂e');
  const DIFF = { EASY: 'Facile', MEDIUM: 'Intermédiaire', HARD: 'Difficile' };

  /* --- API --- */
  const session = () => { try { return JSON.parse(sessionStorage.getItem(KEY)); } catch (e) { return null; } };
  const MESSAGES = {
    'Invalid email or password': 'Adresse e-mail ou mot de passe incorrect.', 'Email already in use': 'Un compte existe déjà avec cette adresse e-mail.',
    'Email already registered': 'Un compte existe déjà avec cette adresse e-mail.', 'Too many attempts': 'Trop de tentatives. Patientez une minute avant de recommencer.'
  };
  async function api(path, body, token) {
    let res;
    try {
      res = await fetch(API + path, {
        method: body ? 'POST' : 'GET',
        headers: Object.assign({}, body && { 'Content-Type': 'application/json' }, token && { Authorization: 'Bearer ' + token }),
        body: body ? JSON.stringify(body) : undefined
      });
    } catch (e) { throw new Error('Le service est momentanément indisponible. Réessayez dans quelques instants.'); }
    const data = res.status === 204 ? null : await res.json().catch(() => null);
    if (res.ok) return data;
    const err = new Error(MESSAGES[data && data.message] || (res.status >= 500 ? 'Le service a rencontré une erreur. Réessayez plus tard.' : 'Vérifiez les informations saisies, puis réessayez.'));
    err.status = res.status;
    throw err;
  }
  /** Chargement d'un bloc, avec une erreur lisible et un bouton de reprise. */
  async function block(sel, fetcher, render) {
    const el = $(sel);
    if (!el) return;
    el.innerHTML = '<div class="loading"><span class="sr-only">Chargement…</span><i></i><i></i><i></i></div>';
    try { render(el, await fetcher()); }
    catch (err) {
      put(el, html`<div class="state">${ico('wifi-off')}<p>${err.message}</p><button type="button" class="btn outline">Réessayer</button></div>`);
      $('button', el).onclick = () => block(sel, fetcher, render);
    }
  }
  const nothing = text => html`<div class="state">${ico('sprout')}<p>${text}</p></div>`;

  /* --- En-tête --- */
  document.querySelectorAll('[data-icon]').forEach(el => { el.innerHTML = icon(el.dataset.icon); });
  const toggle = $('.menu-toggle');
  const setMenu = open => {
    document.body.classList.toggle('menu-open', open);
    toggle.setAttribute('aria-expanded', open);
    toggle.setAttribute('aria-label', open ? 'Fermer le menu' : 'Ouvrir le menu');
    toggle.innerHTML = icon(open ? 'x' : 'menu');
  };
  toggle.onclick = () => setMenu(toggle.getAttribute('aria-expanded') !== 'true');
  document.addEventListener('keydown', e => { if (e.key === 'Escape' && document.body.classList.contains('menu-open')) { setMenu(false); toggle.focus(); } });
  const themeButton = $('[data-theme-toggle]');
  const showTheme = () => {
    const dark = document.documentElement.dataset.theme === 'dark';
    themeButton.innerHTML = icon(dark ? 'sun' : 'moon');
    themeButton.setAttribute('aria-label', dark ? 'Passer en mode clair' : 'Passer en mode sombre');
  };
  themeButton.onclick = () => {
    const t = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = t;
    localStorage.setItem('eco_theme', t);
    showTheme();
  };
  showTheme();
  if (session()) { const a = $('[data-account]'); a.textContent = 'Mon espace'; a.href = 'mon-espace.html'; }
  drawContours(document);

  /* --- Cernes : une par action validée --- */
  function rings(el, total) {
    const groups = total > 60 ? Math.ceil(total / 60) : 1;
    const n = Math.floor(total / groups);
    const gap = Math.min(15, 172 / Math.max(n, 1));
    let paths = '';
    for (let i = 1; i <= n; i++) {
      const r = 10 + i * gap;
      const pts = Array.from({ length: 48 }, (_, k) => {
        const a = k / 48 * Math.PI * 2;
        const wave = 1 + .045 * Math.sin(a * 3 + 1.1 + i * .05) + .03 * Math.sin(a * 5 + 2 + i * .11) + .012 * Math.sin(a * 9 + i);
        return [200 + Math.cos(a) * r * wave, 200 + Math.sin(a) * r * wave * .97];
      });
      const mid = (p, q) => ((p[0] + q[0]) / 2).toFixed(1) + ' ' + ((p[1] + q[1]) / 2).toFixed(1);
      let d = 'M' + mid(pts[47], pts[0]);
      pts.forEach((p, k) => { d += 'Q' + p[0].toFixed(1) + ' ' + p[1].toFixed(1) + ' ' + mid(p, pts[(k + 1) % 48]); });
      paths += '<path style="--i:' + i + '" class="' + (i === n ? 'last' : i % 5 === 0 ? 'major' : '') + '" d="' + d + 'Z"/>';
    }
    // Un arbre jeune est cadré de plus près pour rester lisible.
    const half = Math.min(200, Math.max(70, (10 + n * gap) * 1.12));
    el.innerHTML = '<svg viewBox="' + [200 - half, 200 - half, half * 2, half * 2].join(' ') + '" aria-hidden="true"><circle cx="200" cy="200" r="3"/>' + paths + '</svg>';
    el.setAttribute('aria-label', groups === 1 ? 'Cernes d’un arbre : ' + count(n, 'cerne', 'cernes') + ' pour ' + count(total, 'action validée', 'actions validées')
      : 'Cernes d’un arbre : un cerne pour ' + groups + ' actions validées');
    return groups;
  }

  /* --- Données publiques --- */
  const card = c => html`<article class="card challenge"><div class="card-art"><canvas data-contours="${c.title}" data-gap=".12"></canvas><span class="cat">${catIco(c.icon)}</span></div>
    <div class="card-body"><p class="category">${c.category}</p><h3>${c.title}</h3><p>${c.description}</p><ul class="meta"><li class="gold">${ico('star')}${count(c.points, 'point')}</li><li>${DIFF[c.difficulty]}</li><li>${ico('clock')}Jusqu’au ${date(c.endDate)}</li></ul>
    ${c.instructions ? html`<details><summary>Consignes</summary><p class="pre">${c.instructions}</p></details>` : ''}</div></article>`;
  async function challenges(params) {
    const [cats, list] = await Promise.all([api('/categories'), api('/challenges?' + new URLSearchParams(Object.assign({ status: 'ACTIVE' }, params)))]);
    list.content.forEach(c => { const k = cats.find(x => x.id === c.categoryId) || {}; c.category = k.name; c.icon = k.icon; });
    return { cats, list };
  }

  function stats() {
    block('[data-stats]', () => api('/public/stats'), (el, s) => {
      const box = $('[data-rings]');
      const groups = rings(box, s.validatedActions);
      put(el, html`<p class="huge">${num(s.validatedActions)}</p><p class="huge-label">${s.validatedActions >= 2 ? 'actions validées' : 'action validée'}</p>
        <dl class="figures"><div><dt>participants</dt><dd>${num(s.members)}</dd></div><div><dt>${s.openChallenges >= 2 ? 'défis ouverts' : 'défi ouvert'}</dt><dd>${num(s.openChallenges)}</dd></div><div><dt>${s.teams >= 2 ? 'équipes' : 'équipe'}</dt><dd>${num(s.teams)}</dd></div></dl>`);
      $('[data-stats-note]').textContent = s.since ? 'Du ' + date(s.since) + ' au ' + date(s.until) + '. ' + (groups > 1 ? 'Chaque cerne représente ' + groups + ' actions validées.' : 'Chaque cerne représente une action validée.') : 'La première action validée tracera le premier cerne.';
      const cats = $('[data-categories]');
      if (cats) {
        const max = Math.max(1, ...s.byCategory.map(c => c.actions));
        put(cats, s.byCategory.length ? html`<ul class="bars">${s.byCategory.map(c => html`<li><span class="cat">${catIco(c.icon)}</span><span>${c.name}</span><b>${count(c.actions, 'action')}</b><span class="bar"><i style="width:${(c.actions / max * 100).toFixed(1)}%"></i></span></li>`)}</ul>` : nothing('Aucune action validée pour le moment.'));
      }
      const impact = $('[data-impact]');
      if (impact) put(impact, s.impact.length ? html`<div class="impacts">${s.impact.map(i => html`<article class="card pad"><p class="big">${num(i.total_value)} <small>${unit(i.unit, true)}</small></p><h3>${i.label}</h3><dl><dt>Actions prises en compte</dt><dd>${num(i.calculations)}</dd><dt>Période</dt><dd>Du ${date(i.since)} au ${date(i.until)}</dd><dt>Facteur</dt><dd>${num(i.factor_value)} ${unit(i.unit)}, version ${i.factor_version}</dd><dt>Source</dt><dd>${i.source}</dd></dl></article>`)}</div>`
        : nothing('Aucun impact calculé pour le moment. Un chiffre apparaîtra dès qu’une action validée sera reliée à un facteur documenté.'));
    });
  }

  const pages = {
    index() {
      stats();
      block('[data-challenges]', () => challenges({ size: 3, sort: 'endDate,asc' }), (el, r) => put(el, r.list.content.length ? r.list.content.map(card) : nothing('Aucun défi n’est ouvert en ce moment. Revenez bientôt.')));
    },
    impact: stats,
    defis() {
      const form = $('.filters');
      let current = 0;
      const show = () => block('[data-list]', () => challenges(Object.assign({ size: 12, page: current, sort: 'endDate,asc' }, Object.fromEntries([...new FormData(form)].filter(e => e[1])))), (el, r) => {
        if (form.categoryId.options.length === 1) r.cats.forEach(c => form.categoryId.add(new Option(c.name, c.id)));
        $('[data-count]').textContent = r.list.totalElements ? count(r.list.totalElements, 'défi ouvert', 'défis ouverts') : '';
        put(el, r.list.content.length ? r.list.content.map(card) : nothing('Aucun défi ne correspond à ces critères. Essayez une autre catégorie.'));
        const pager = $('[data-pager]');
        put(pager, r.list.totalPages > 1 ? html`<button type="button" class="btn outline" data-d="-1">Précédents</button><span>Page ${r.list.page + 1} sur ${r.list.totalPages}</span><button type="button" class="btn outline" data-d="1">Suivants</button>` : '');
        pager.querySelectorAll('button').forEach(b => {
          b.disabled = current + Number(b.dataset.d) < 0 || current + Number(b.dataset.d) >= r.list.totalPages;
          b.onclick = () => { current += Number(b.dataset.d); show(); form.scrollIntoView(); };
        });
      });
      let timer;
      form.onsubmit = e => { e.preventDefault(); current = 0; show(); };
      form.oninput = () => { clearTimeout(timer); timer = setTimeout(() => { current = 0; show(); }, 300); };
      show();
    },
    'comment-ca-marche'() {
      block('[data-progression]', () => api('/public/progression'), (el, p) => put(el, html`<ol class="levels">${p.levels.map(l => html`<li><b>${l.level}</b><strong>${l.title}</strong><span>${l.xp_required ? 'dès ' + num(l.xp_required) + ' XP' : 'au départ'}</span></li>`)}</ol>
        <ul class="badges">${p.badges.map(b => html`<li><span class="cat gold">${ico('award')}</span><div><strong>${b.name}</strong><p>${b.description}</p></div></li>`)}</ul>`));
    },
    communaute() {
      block('[data-teams]', () => api('/public/teams'), (el, list) => put(el, list.length ? html`<ul class="teams">${list.map(t => html`<li class="card pad"><h3>${t.name}</h3><p>${t.description}</p><ul class="meta"><li>${ico('users-round')}${count(t.members, 'membre')}</li><li>${ico('circle-check')}${count(t.actions, 'action validée', 'actions validées')}</li></ul></li>`)}</ul>` : nothing('Aucune équipe pour le moment. Créez la première depuis l’application.')));
    },
    recompenses() {
      block('[data-rewards]', () => api('/rewards?size=50&sort=' + encodeURIComponent('points_cost,asc')), (el, r) => put(el, r.content.length ? r.content.map(x => html`<article class="card pad reward ${x.stock === 0 ? 'off' : ''}"><span class="cat gold">${ico('gift')}</span><h3>${x.name}</h3><p>${x.description}</p><p class="big gold">${num(x.points_cost)} <small>points</small></p>
        <p class="muted">${x.stock === 0 ? 'Épuisée pour le moment' : x.stock == null ? 'Disponible sans limite de stock' : count(x.stock, 'exemplaire disponible', 'exemplaires disponibles')}${x.available_until ? ', jusqu’au ' + date(x.available_until) : ''}</p>${x.conditions ? html`<p class="muted">${x.conditions}</p>` : ''}</article>`) : nothing('Le catalogue est en préparation.')));
    },
    'mon-espace'() {
      const s = session();
      if (!s) return location.replace('connexion.html');
      const leave = () => { sessionStorage.removeItem(KEY); location.replace('connexion.html'); };
      block('[data-account-page]', () => Promise.all([api('/users/me', null, s.token), api('/me/progression', null, s.token), api('/participations/me', null, s.token)]).catch(e => { if (e.status === 401 || e.status === 403) leave(); throw e; }), (el, [u, g, list]) => {
        const done = list.filter(p => p.status === 'APPROVED').length;
        const LABEL = { PENDING: ['En attente', 'clock'], APPROVED: ['Approuvée', 'check'], REJECTED: ['Refusée', 'x'] };
        put(el, html`<div class="account-head"><div class="rings" data-mine role="img"></div><div><h1>Bonjour ${u.fullName}</h1><p class="muted">${done ? 'Vos ' + count(done, 'cerne') + ', un par action validée.' : 'Votre première action validée tracera votre premier cerne.'}</p>
            <dl class="figures"><div class="gold"><dt>points à dépenser</dt><dd>${num(u.totalPoints)}</dd></div><div><dt>niveau${g.title ? ', ' + g.title : ''}</dt><dd>${num(g.level)}</dd></div><div><dt>actions validées</dt><dd>${num(done)}</dd></div></dl><button type="button" class="btn outline" data-logout>Se déconnecter</button></div></div>
          <h2>Mes participations</h2>${list.length ? html`<ul class="participations">${list.map(p => html`<li><div><strong>${p.challengeTitle}</strong><p class="muted">Envoyée le ${date(p.submittedAt)}${p.reviewComment ? '. « ' + p.reviewComment + ' »' : ''}</p></div><span class="tag ${p.status}">${ico(LABEL[p.status][1])}${LABEL[p.status][0]}</span></li>`)}</ul>` : nothing('Vous n’avez pas encore envoyé de preuve. Choisissez un défi, puis participez depuis l’application.')}`);
        if (done === 1) $('.account-head .muted').textContent = 'Votre premier cerne, pour votre première action validée.';
        rings($('[data-mine]'), done);
        $('[data-logout]').onclick = async () => { try { await api('/auth/logout', { refreshToken: s.refreshToken }, s.token); } catch (e) { /* la session locale est fermée dans tous les cas */ } leave(); };
      });
    }
  };

  /* --- Formulaires --- */
  const forms = {
    async contact(v, form, say) { await api('/public/contact', v); form.reset(); say('Merci, votre message est bien arrivé. Nous vous répondrons par e-mail.', true); },
    async connexion(v) { enter(await api('/auth/login', v)); },
    async inscription(v) { delete v.terms; enter(await api('/auth/register', v)); }
  };
  function enter(auth) {
    if ((auth.user.roles || []).some(r => /ADMIN|MODERATOR/.test(r))) { location.href = window.ECO_ADMIN_URL; return; }
    sessionStorage.setItem(KEY, JSON.stringify({ token: auth.token, refreshToken: auth.refreshToken }));
    location.href = 'mon-espace.html';
  }
  const form = $('[data-form]');
  if (form) form.addEventListener('submit', async e => {
    e.preventDefault();
    const box = $('.form-message', form), button = $('[type=submit]', form);
    const say = (text, ok) => { box.textContent = text; box.classList.toggle('ok', !!ok); box.hidden = false; };
    box.hidden = true;
    const bad = [...form.elements].find(f => f.willValidate && !f.checkValidity());
    [...form.elements].forEach(f => f.removeAttribute('aria-invalid'));
    if (bad) {
      bad.setAttribute('aria-invalid', 'true');
      const label = bad.type === 'checkbox' ? '' : bad.labels[0].firstChild.textContent.trim();
      say(bad.type === 'checkbox' ? 'Acceptez les conditions d’utilisation pour créer votre compte.' : bad.validity.valueMissing ? 'Complétez le champ « ' + label + ' ».' : bad.validity.typeMismatch ? 'Cette adresse e-mail n’est pas valide.' : 'Le champ « ' + label + ' » est trop court : ' + bad.minLength + ' caractères au minimum.');
      return bad.focus();
    }
    button.disabled = true;
    try { await forms[form.dataset.form](Object.fromEntries(new FormData(form)), form, say); }
    catch (err) { say(err.message); }
    finally { button.disabled = false; }
  });

  if (pages[page]) pages[page]();
})();
