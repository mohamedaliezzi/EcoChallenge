(function () {
  const { html, ico, num } = UI;

  Pages.users = {
    title: 'Utilisateurs',
    render(el) {
      UI.table(el, {
        label: 'Comptes', sort: 'id,desc',
        filters: [{ name: 'q', search: 'Nom ou adresse e-mail' }, { name: 'role', label: 'Rôle', options: Object.entries(UI.ROLES) }, { name: 'enabled', label: 'Statut', options: [['true', 'Actif'], ['false', 'Désactivé']] }],
        fetch: p => Api.get('/api/v1/admin/users', p),
        empty: ['Aucun compte', 'Les inscriptions apparaîtront ici.'],
        columns: [
          { label: 'Personne', sort: 'full_name', className: 'main', cell: u => html`<div class="cell-icon"><span class="avatar">${UI.initials(u.full_name)}</span><div><strong>${u.full_name}</strong><small>${u.email}</small></div></div>` },
          { label: 'Ville', cell: u => u.city || html`<span class="muted">Non renseignée</span>` },
          { label: 'Points', sort: 'total_points', className: 'n gold', cell: u => num(u.total_points) },
          { label: 'Inscription', sort: 'created_at', cell: u => UI.date(u.created_at) },
          { label: 'Statut', cell: u => u.enabled ? UI.tag('Actif', 'ok', 'check') : UI.tag('Désactivé', 'bad', 'ban') },
          { label: '', className: 'row-actions', cell: () => html`<button type="button" class="btn outline small" data-do="open">Ouvrir</button>` }
        ],
        actions: { open: detail }
      });
    }
  };

  async function detail(row, done) {
    const d = UI.drawer(row.full_name, html`<div data-body></div>`);
    const body = d.querySelector('[data-body]');
    const show = () => UI.load(body, () => Api.get('/api/v1/users/' + row.id), u => {
      const role = UI.mainRole(u.roles), self = Api.user().id === u.id;
      UI.mount(body, html`<div class="profile"><span class="avatar big">${UI.initials(u.fullName)}</span><div><p>${u.email}</p><p class="muted">${[u.city, 'compte no ' + u.id].filter(Boolean).join(', ')}</p><p>${UI.tag(UI.ROLES[role], role === 'PARTICIPANT' ? '' : 'info', role === 'PARTICIPANT' ? 'user' : 'user-cog')} ${row.enabled ? '' : UI.tag('Désactivé', 'bad', 'ban')}</p></div><p class="big-number gold">${num(u.totalPoints)}<small>points</small></p></div>
        ${u.bio ? html`<p class="bio">${u.bio}</p>` : ''}
        <div class="button-row"><button type="button" class="btn outline small" data-role>${ico('user-cog')}Changer le rôle</button><button type="button" class="btn outline small" data-points>${ico('coins')}Ajouter des points</button>${self ? '' : html`<button type="button" class="btn small ${row.enabled ? 'danger-outline' : 'outline'}" data-toggle>${ico(row.enabled ? 'ban' : 'check')}${row.enabled ? 'Désactiver' : 'Réactiver'}</button>`}</div>
        <div data-tabs></div>`);
      body.querySelector('[data-role]').onclick = () => UI.formDialog({
        title: 'Changer le rôle', intro: u.fullName + ' devra se reconnecter pour utiliser ses nouveaux droits.', submit: 'Changer le rôle',
        fields: [{ name: 'role', label: 'Rôle', type: 'select', required: true, value: role, options: Object.entries(UI.ROLES), wide: true }],
        check: v => self && v.role !== 'ADMIN' ? 'Vous ne pouvez pas retirer votre propre rôle d’administrateur.' : '',
        save: async v => { await Api.put('/api/v1/admin/users/' + u.id + '/role', v); UI.toast('Rôle modifié.'); show(); done(); }
      });
      body.querySelector('[data-points]').onclick = () => UI.formDialog({
        title: 'Ajouter des points', intro: 'L’ajout est inscrit dans l’historique du participant et dans le journal d’audit.', submit: 'Ajouter',
        fields: [{ name: 'amount', label: 'Points', type: 'number', min: 1, max: 10000, required: true }, { name: 'reason', label: 'Motif', required: true, maxlength: 300, wide: true }],
        save: async v => { await Api.post('/api/v1/admin/users/' + u.id + '/points/adjust', v); UI.toast('Points ajoutés.'); show(); done(); }
      });
      const toggle = body.querySelector('[data-toggle]');
      if (toggle) toggle.onclick = async () => {
        if (row.enabled && !await UI.confirmAction({ title: 'Désactiver ce compte ?', text: u.fullName + ' sera déconnecté(e) de tous ses appareils et ne pourra plus se connecter. Ses données sont conservées.', label: 'Désactiver', danger: true })) return;
        try { await Api.patch('/api/v1/admin/users/' + u.id + '/status', { enabled: !row.enabled }); row.enabled = !row.enabled; UI.toast(row.enabled ? 'Compte réactivé.' : 'Compte désactivé.'); show(); done(); } catch (e) { UI.toast(e.message, 'bad'); }
      };
      UI.tabs(body.querySelector('[data-tabs]'), [{ label: 'Participations', render: p => participations(p, u.id) }, { label: 'Points', render: p => points(p, u.id) }]);
    });
    show();
  }
  const participations = (el, id) => UI.load(el, () => Api.get('/api/v1/admin/moderation/search', { userId: id, size: 50 }), r => UI.mount(el, r.content.length
    ? html`<ul class="feed">${r.content.map(p => html`<li><div><strong>${p.challengeTitle}</strong><p>${UI.dateTime(p.submittedAt)}${p.reviewComment ? '. ' + p.reviewComment : ''}</p></div>${UI.status(p.status)}</li>`)}</ul>` : UI.empty('Aucune participation', 'Ce compte n’a pas encore envoyé de preuve.')), 3);
  const points = (el, id) => UI.load(el, () => Api.get('/api/v1/admin/users/' + id + '/points', { size: 50 }), r => UI.mount(el, r.content.length
    ? html`<ul class="feed">${r.content.map(p => html`<li><div><strong>${p.description || p.reference}</strong><p>${UI.dateTime(p.created_at)}</p></div><b class="${p.amount > 0 ? 'gold' : ''}">${p.amount > 0 ? '+' : ''}${num(p.amount)}</b></li>`)}</ul>` : UI.empty('Aucun mouvement', 'Les points gagnés et dépensés s’afficheront ici.')), 3);
})();
