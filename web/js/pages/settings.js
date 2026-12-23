(function () {
  const { html, ico, mount, num } = UI;
  const GOALS = { APPROVED_PARTICIPATIONS: 'Preuves approuvées', CATEGORY_PARTICIPATIONS: 'Preuves approuvées dans une catégorie', POINTS_EARNED: 'Points gagnés', XP_EARNED: 'Expérience gagnée', STREAK_DAYS: 'Jours de suite' };
  const code = s => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toUpperCase().replace(/[^A-Z0-9]+/g, '_').replace(/^_|_$/g, '').slice(0, 40) + '_' + Date.now().toString(36).toUpperCase();
  Pages.settings = {
    title: 'Paramètres',
    render(el) {
      const all = [{ label: 'Facteurs d’impact', render: factors }, { label: 'Missions', render: missions }, { label: 'Saisons', render: seasons }, { label: 'Niveaux et badges', render: levels }];
      UI.tabs(el, (Api.isAdmin() ? all : []).concat({ label: 'Mon compte', render: account }));
    }
  };
  const factors = el => UI.load(el, () => Api.get('/api/v1/admin/impact/factors', { size: 100 }), r => {
    mount(el, html`<p class="muted intro">Un facteur sans valeur ni source n’est jamais utilisé dans un calcul. Chaque modification crée une nouvelle version ; l’historique déjà calculé ne change pas.</p><div class="tiles">${r.content.map((f, i) => html`<article class="card"><h3>${f.label}</h3>${f.factor_value == null ? UI.tag('Non documenté', 'warn', 'triangle-alert') : html`<p class="big-number">${num(f.factor_value)}<small>${UI.impactUnit(f.unit, false)}</small></p>`}<p class="muted">${f.factor_value == null ? 'Aucun impact calculé pour ce facteur.' : 'Source : ' + f.source}</p><div class="tile-foot"><small>Version ${f.version}</small><button type="button" class="btn outline small" data-i="${i}">${ico('pencil')}${f.factor_value == null ? 'Documenter' : 'Modifier'}</button></div></article>`)}</div>`);
    el.querySelector('.tiles').onclick = e => {
      const b = e.target.closest('[data-i]'); if (!b) return;
      const f = r.content[b.dataset.i];
      UI.formDialog({ title: f.label, intro: 'N’indiquez qu’une valeur issue d’une source vérifiable.',
        fields: [{ name: 'value', label: 'Valeur en ' + UI.impactUnit(f.unit, false), type: 'number', min: 0, step: 'any', required: true, value: f.factor_value }, { name: 'source', label: 'Source', required: true, maxlength: 300, wide: true, value: f.factor_value == null ? '' : f.source, help: 'Organisme, document et année.' }],
        save: async v => { await Api.put('/api/v1/admin/impact/factors/' + f.code, v); UI.toast('Facteur enregistré.'); factors(el); } });
    };
  });
  async function missions(el) {
    mount(el, html`<div class="panel-actions"><button type="button" class="btn" data-add>${ico('plus')}Nouvelle mission</button></div><div data-t></div>`);
    const t = UI.table(el.querySelector('[data-t]'), {
      label: 'Missions', sort: 'id,desc', fetch: p => Api.get('/api/v1/missions', p), empty: ['Aucune mission', 'Une mission fixe un objectif commun sur une période.'],
      columns: [{ label: 'Mission', className: 'main', cell: m => html`<strong>${m.title}</strong><small>${m.description}</small>` }, { label: 'Objectif', cell: m => html`${num(m.target_value)}<small>${GOALS[m.mission_type] || m.mission_type}</small>` },
        { label: 'Gain', className: 'gold', cell: m => html`${UI.plural(m.points_reward, 'point')}<small>${num(m.xp_reward)} XP</small>` }, { label: 'Période', cell: m => m.end_date ? 'Jusqu’au ' + UI.date(m.end_date) : 'Sans limite' },
        { label: 'Statut', cell: m => m.active ? UI.tag('Active', 'ok', 'check') : UI.tag('Suspendue', '', 'ban') }, { label: '', className: 'row-actions', cell: m => html`<button type="button" class="btn outline small" data-do="toggle">${m.active ? 'Suspendre' : 'Activer'}</button>` }],
      actions: { toggle: async (m, done) => { try { await Api.patch('/api/v1/admin/missions/' + m.id + '?active=' + !m.active); UI.toast(m.active ? 'Mission suspendue.' : 'Mission activée.'); done(); } catch (e) { UI.toast(e.message, 'bad'); } } }
    });
    el.querySelector('[data-add]').onclick = async () => {
      let cats; try { cats = await Api.get('/api/v1/categories'); } catch (e) { return UI.toast(e.message, 'bad'); }
      UI.formDialog({ title: 'Nouvelle mission', submit: 'Créer la mission',
        fields: [{ name: 'title', label: 'Titre', required: true, maxlength: 180, wide: true }, { name: 'description', label: 'Description', type: 'textarea', required: true, maxlength: 500, wide: true },
          { name: 'missionType', label: 'Type d’objectif', type: 'select', required: true, options: Object.entries(GOALS) }, { name: 'targetValue', label: 'Objectif à atteindre', type: 'number', min: 1, required: true },
          { name: 'categoryId', label: 'Catégorie', type: 'select', options: [['', 'Toutes']].concat(cats.map(c => [c.id, c.name])), wide: true },
          { name: 'pointsReward', label: 'Points offerts', type: 'number', min: 0, value: 0, required: true }, { name: 'xpReward', label: 'Expérience offerte', type: 'number', min: 0, value: 0, required: true },
          { name: 'startDate', label: 'Début', type: 'date' }, { name: 'endDate', label: 'Fin', type: 'date' }],
        check: v => v.missionType === 'CATEGORY_PARTICIPATIONS' && !v.categoryId ? 'Choisissez la catégorie concernée.' : v.startDate && v.endDate && v.endDate < v.startDate ? 'La date de fin doit suivre la date de début.' : '',
        save: async v => { v.code = code(v.title); v.categoryId = v.missionType === 'CATEGORY_PARTICIPATIONS' ? Number(v.categoryId) : null; await Api.post('/api/v1/admin/missions', v); UI.toast('Mission créée.'); t.refresh(); } });
    };
  }
  function seasons(el) {
    mount(el, html`<div class="panel-actions"><button type="button" class="btn" data-add>${ico('plus')}Nouvelle saison</button></div><div data-t></div>`);
    const box = el.querySelector('[data-t]');
    const show = () => UI.load(box, () => Api.get('/api/v1/seasons', { size: 50 }), r => {
      mount(box, r.content.length ? html`<div class="tiles">${r.content.map((s, i) => html`<article class="card"><h3>${s.name}</h3><p class="muted">Du ${UI.date(s.start_date)} au ${UI.date(s.end_date)}</p><div class="tile-foot"><span></span><button type="button" class="btn outline small" data-i="${i}">${ico('trophy')}Classement</button></div></article>`)}</div>` : UI.empty('Aucune saison', 'Une saison remet le classement à zéro sur une période donnée.'));
      box.onclick = e => { const b = e.target.closest('[data-i]'); if (b) ranking(r.content[b.dataset.i]); };
    });
    el.querySelector('[data-add]').onclick = () => UI.formDialog({ title: 'Nouvelle saison', submit: 'Créer la saison',
      fields: [{ name: 'name', label: 'Nom', required: true, maxlength: 120, wide: true }, { name: 'startDate', label: 'Début', type: 'date', required: true }, { name: 'endDate', label: 'Fin', type: 'date', required: true }, { name: 'description', label: 'Description', type: 'textarea', maxlength: 500, wide: true }],
      check: v => v.endDate < v.startDate ? 'La date de fin doit suivre la date de début.' : '', save: async v => { v.code = code(v.name); await Api.post('/api/v1/admin/seasons', v); UI.toast('Saison créée.'); show(); } });
    show();
  }
  function ranking(s) {
    const d = UI.drawer(s.name, html`<div data-b></div>`), b = d.querySelector('[data-b]');
    UI.load(b, () => Api.get('/api/v1/seasons/' + s.id + '/ranking', { size: 50 }), r => { const rows = r.content || r.ranking || r; mount(b, rows.length ? html`<ul class="feed">${rows.map(p => html`<li><span class="avatar">${p.rank_position}</span><div><strong>${p.full_name}</strong><p>${p.city || ''}</p></div><b class="gold">${num(p.points)}</b></li>`)}</ul>` : UI.empty('Classement vide', 'Aucun point gagné pendant cette saison.')); }, 4);
  }
  const levels = el => UI.load(el, () => Api.get('/api/v1/public/progression'), p => mount(el, html`<p class="muted intro">Ces règles sont appliquées par le serveur à chaque approbation. Elles se modifient par une migration de la base de données.</p><div class="split even"><div class="card"><h3>Niveaux</h3><ul class="feed">${p.levels.map(l => html`<li><span class="avatar">${l.level}</span><div><strong>${l.title}</strong></div><span>${l.xp_required ? 'dès ' + num(l.xp_required) + ' XP' : 'au départ'}</span></li>`)}</ul></div>
    <div class="card"><h3>Badges</h3><ul class="feed">${p.badges.map(b => html`<li><span class="cat gold">${ico('award')}</span><div><strong>${b.name}</strong><p>${b.description}</p></div></li>`)}</ul></div></div>`));
  function account(el) {
    const u = Api.user();
    mount(el, html`<div class="split even"><div class="card"><h3>${u.fullName}</h3><p class="muted">${u.email}</p><p>${UI.tag(UI.ROLES[UI.mainRole(u.roles)], 'info', 'user-cog')}</p><h3>Affichage</h3>${UI.segmented('Thème', [['dark', 'Sombre'], ['light', 'Clair']], App.theme())}<p class="muted">API utilisée : ${Api.base}</p></div>
      <form class="card"><h3>Changer mon mot de passe</h3><div class="form-grid">${UI.field({ name: 'oldPassword', label: 'Mot de passe actuel', type: 'password', required: true, autocomplete: 'current-password', wide: true })}${UI.field({ name: 'newPassword', label: 'Nouveau mot de passe', type: 'password', required: true, minlength: 8, maxlength: 100, autocomplete: 'new-password', wide: true, help: 'Huit caractères au minimum.' })}</div><p class="form-error" role="alert" hidden></p><div class="actions"><button class="btn" type="submit">Changer le mot de passe</button></div></form></div>`);
    UI.onSegment(el, App.setTheme);
    UI.onSubmit(el.querySelector('form'), async v => { await Api.post('/api/v1/users/me/change-password', v); Api.clear(); App.start(); UI.toast('Mot de passe changé. Reconnectez-vous.'); });
  }
})();
