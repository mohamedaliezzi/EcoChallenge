(function () {
  const { html, ico, num } = UI;

  Pages.rewards = {
    title: 'Récompenses',
    actions: () => html`<button type="button" class="btn" data-new>${ico('plus')}Nouvelle récompense</button>`,
    render(el) {
      let current;
      UI.tabs(el, [{ label: 'Catalogue', render: p => { current = catalog(p); } }, { label: 'Attributions', render: p => { current = null; granted(p); } }]);
      document.querySelector('[data-new]').onclick = () => form(null, () => current && current.refresh());
    }
  };

  function window_(r) {
    if (r.available_from && r.available_until) return 'Du ' + UI.date(r.available_from) + ' au ' + UI.date(r.available_until);
    if (r.available_from) return 'À partir du ' + UI.date(r.available_from);
    if (r.available_until) return 'Jusqu’au ' + UI.date(r.available_until);
    return 'Toute l’année';
  }
  const catalog = el => UI.table(el, {
    label: 'Catalogue des récompenses', sort: 'points_cost,asc',
    fetch: p => Api.get('/api/v1/rewards/admin/all', p),
    empty: ['Catalogue vide', 'Ajoutez une première récompense à échanger contre des points.'],
    columns: [
      { label: 'Récompense', sort: 'name', className: 'main', cell: r => html`<div class="cell-icon"><span class="cat gold">${ico('gift')}</span><div><strong>${r.name}</strong><small>${r.conditions || r.description || 'Sans condition particulière'}</small></div></div>` },
      { label: 'Coût', sort: 'points_cost', className: 'n gold', cell: r => num(r.points_cost) },
      { label: 'Stock', sort: 'stock', className: 'n', cell: r => r.stock == null ? 'Illimité' : r.stock === 0 ? html`<span class="bad">Épuisé</span>` : num(r.stock) },
      { label: 'Disponibilité', cell: window_ },
      { label: 'Statut', cell: r => r.active ? UI.tag('Active', 'ok', 'check') : UI.tag('Désactivée', '', 'ban') },
      { label: '', className: 'row-actions', cell: () => html`${UI.rowButton('edit', 'Modifier', 'pencil')}${UI.rowButton('remove', 'Supprimer', 'trash-2', 'bad')}` }
    ],
    actions: {
      edit: form,
      remove: async (r, done) => {
        if (!await UI.confirmAction({ title: 'Supprimer cette récompense ?', text: '« ' + r.name + ' » disparaîtra du catalogue. Si elle a déjà été échangée, désactivez-la plutôt.', label: 'Supprimer', danger: true })) return;
        try { await Api.del('/api/v1/rewards/admin/' + r.id); UI.toast('Récompense supprimée.'); done(); } catch (e) { UI.toast(e.message, 'bad'); }
      }
    }
  });
  const granted = el => UI.table(el, {
    label: 'Attributions', fetch: p => Api.get('/api/v1/rewards/admin/redemptions', { page: p.page, size: p.size }),
    empty: ['Aucun échange', 'Les récompenses échangées par les participants s’afficheront ici.'],
    columns: [
      { label: 'Participant', className: 'main', cell: r => html`<div class="cell-icon"><span class="avatar">${UI.initials(r.user_name)}</span><strong>${r.user_name}</strong></div>` },
      { label: 'Récompense', cell: r => r.reward_name }, { label: 'Points', className: 'n gold', cell: r => num(r.points_spent) },
      { label: 'Date', cell: r => UI.dateTime(r.created_at) }, { label: 'Statut', cell: r => UI.status(r.status) }
    ]
  });
  function form(r, done) {
    const v = r || { active: true };
    UI.formDialog({
      title: r ? 'Modifier la récompense' : 'Nouvelle récompense',
      fields: [
        { name: 'name', label: 'Nom', value: v.name, required: true, maxlength: 150, wide: true },
        { name: 'description', label: 'Description', type: 'textarea', value: v.description, maxlength: 1000, wide: true },
        { name: 'pointsCost', label: 'Coût en points', type: 'number', min: 0, required: true, value: v.points_cost },
        { name: 'stock', label: 'Stock', type: 'number', min: 0, value: v.stock, help: 'Laissez vide pour un stock illimité.' },
        { name: 'availableFrom', label: 'Disponible à partir du', type: 'date', value: v.available_from },
        { name: 'availableUntil', label: 'Jusqu’au', type: 'date', value: v.available_until },
        { name: 'conditions', label: 'Conditions', value: v.conditions, maxlength: 500, wide: true },
        { name: 'active', label: 'Visible dans le catalogue', type: 'switch', value: v.active, wide: true }
      ],
      check: x => x.availableFrom && x.availableUntil && x.availableUntil < x.availableFrom ? 'La fin de disponibilité doit suivre le début.' : '',
      save: async x => {
        x.imageUrl = v.image_url || null;
        if (r) await Api.put('/api/v1/rewards/admin/' + r.id, x); else await Api.post('/api/v1/rewards/admin', x);
        UI.toast('Récompense enregistrée.'); done();
      }
    });
  }
})();
