(function () {
  const { html, ico, num } = UI;
  Pages.teams = {
    title: 'Équipes',
    render(el) {
      UI.table(el, {
        label: 'Équipes', sort: 'points,desc', fetch: p => Api.get('/api/v1/teams', p),
        empty: ['Aucune équipe', 'Les équipes sont créées par les participants depuis l’application.'],
        columns: [
          { label: 'Équipe', sort: 'name', className: 'main', cell: t => html`<div class="cell-icon"><span class="cat">${ico('users-round')}</span><div><strong>${t.name}</strong><small>${t.description || 'Sans description'}</small></div></div>` },
          { label: 'Responsable', cell: t => t.owner_name }, { label: 'Membres', sort: 'members_count', className: 'n', cell: t => num(t.members_count) },
          { label: 'Points', sort: 'points', className: 'n gold', cell: t => num(t.points) },
          { label: '', className: 'row-actions', cell: () => html`<button type="button" class="btn outline small" data-do="open">Ouvrir</button>` }
        ],
        actions: { open: detail }
      });
    }
  };
  function detail(t) {
    const d = UI.drawer(t.name, html`<p class="bio">${t.description || 'Sans description'}</p><div class="button-row"><button type="button" class="btn outline small" data-notify>${ico('bell')}Prévenir l’équipe</button></div><div data-tabs></div>`);
    d.querySelector('[data-notify]').onclick = () => { d.close(); location.hash = 'notifications?team=' + t.id; };
    UI.tabs(d.querySelector('[data-tabs]'), [
      { label: 'Membres', render: p => UI.load(p, () => Api.get('/api/v1/teams/' + t.id), x => UI.mount(p, html`<ul class="feed">${x.members.map(m => html`<li><span class="avatar">${UI.initials(m.full_name)}</span><div><strong>${m.full_name}</strong><p>${[m.role === 'OWNER' || m.id === t.owner_id ? 'Responsable' : 'Membre', m.city].filter(Boolean).join(', ')}</p></div><b class="gold">${num(m.total_points)}</b></li>`)}</ul>`), 3) },
      { label: 'Invitations', render: p => UI.load(p, () => Api.get('/api/v1/admin/teams/' + t.id + '/invitations'), rows => UI.mount(p, rows.length ? html`<ul class="feed">${rows.map(i => html`<li><div><strong>${i.invitee_name}</strong><p>Par ${i.inviter_name}, ${UI.ago(i.created_at)}</p></div>${UI.status(i.status)}</li>`)}</ul>` : UI.empty('Aucune invitation', 'Cette équipe n’a invité personne pour le moment.')), 3) }
    ]);
  }
})();
