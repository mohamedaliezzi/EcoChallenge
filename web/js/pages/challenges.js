(function () {
  const { html, ico, num } = UI;
  const STATUS = [['ACTIVE', 'Publié'], ['DRAFT', 'Brouillon'], ['INACTIVE', 'Suspendu'], ['ARCHIVED', 'Archivé']];
  const DIFF = Object.entries(UI.DIFFICULTY);

  Pages.challenges = {
    title: 'Défis',
    actions: () => Api.isAdmin() ? html`<button type="button" class="btn" data-new>${ico('plus')}Nouveau défi</button>` : '',
    async render(el) {
      const categories = await Api.get('/api/v1/categories');
      const admin = Api.isAdmin();
      const t = UI.table(el, {
        label: 'Liste des défis', sort: 'id,desc',
        filters: [{ name: 'q', search: 'Titre ou description' }, { name: 'categoryId', label: 'Catégorie', all: 'Toutes', options: categories.map(c => [String(c.id), c.name]) },
          { name: 'difficulty', label: 'Difficulté', all: 'Toutes', options: DIFF }, { name: 'status', label: 'Statut', options: STATUS }],
        fetch: p => Api.get('/api/v1/challenges', p),
        empty: ['Aucun défi', 'Créez le premier défi pour lancer la communauté.'],
        columns: [
          { label: 'Défi', sort: 'title', className: 'main', cell: c => { const cat = categories.find(x => x.id === c.categoryId) || {}; return html`<div class="cell-icon"><span class="cat">${UI.raw(categoryIcon(cat.icon))}</span><div><strong>${c.title}</strong><small>${cat.name}</small></div></div>`; } },
          { label: 'Difficulté', cell: c => UI.DIFFICULTY[c.difficulty] },
          { label: 'Points', sort: 'points', className: 'n gold', cell: c => num(c.points) },
          { label: 'Échéance', sort: 'endDate', cell: c => html`${UI.date(c.endDate)}${c.status === 'ACTIVE' && UI.toDate(c.endDate) < new Date(new Date().toDateString()) ? html`<small class="bad">Terminé</small>` : ''}` },
          { label: 'Statut', cell: c => UI.status(c.status) },
          { label: '', className: 'row-actions', cell: c => admin ? html`${UI.rowButton('impact', 'Impact et médias', 'leaf')}${UI.rowButton('edit', 'Modifier', 'pencil')}${UI.rowButton('remove', 'Supprimer', 'trash-2', 'bad')}` : '' }
        ],
        actions: { edit: (c, r) => form(c, categories, r), remove, impact: extras }
      });
      const add = document.querySelector('[data-new]');
      if (add) add.onclick = () => form(null, categories, t.refresh);
    }
  };

  function form(c, categories, done) {
    const today = new Date(), iso = d => d.toLocaleDateString('sv-SE');
    const v = c || { points: 50, difficulty: 'EASY', status: 'DRAFT', startDate: iso(today), endDate: iso(new Date(today.getFullYear(), today.getMonth() + 1, today.getDate())), categoryId: categories[0] && categories[0].id };
    if (!categories.length) return UI.toast('Créez d’abord une catégorie.', 'bad');
    UI.formDialog({
      title: c ? 'Modifier le défi' : 'Nouveau défi', submit: c ? 'Enregistrer' : 'Créer le défi',
      fields: [
        { name: 'title', label: 'Titre', value: v.title, required: true, maxlength: 180, wide: true },
        { name: 'description', label: 'Description', type: 'textarea', value: v.description, required: true, wide: true },
        { name: 'instructions', label: 'Consignes et critères de preuve', type: 'textarea', rows: 4, value: v.instructions, wide: true, help: 'Ce que la photo ou le document doit montrer. Le modérateur voit ces consignes pendant l’examen.' },
        { name: 'categoryId', label: 'Catégorie', type: 'select', value: v.categoryId, required: true, options: categories.map(x => [x.id, x.name]) },
        { name: 'difficulty', label: 'Difficulté', type: 'select', value: v.difficulty, required: true, options: DIFF },
        { name: 'startDate', label: 'Début', type: 'date', value: v.startDate, required: true },
        { name: 'endDate', label: 'Fin', type: 'date', value: v.endDate, required: true },
        { name: 'points', label: 'Points', type: 'number', min: 0, max: 100000, value: v.points, required: true },
        { name: 'status', label: 'Statut', type: 'select', value: v.status, required: true, options: STATUS },
        { name: 'imageUrl', label: 'Adresse de l’image', value: v.imageUrl, maxlength: 500, wide: true, placeholder: 'https://' }
      ],
      check: x => x.endDate < x.startDate ? 'La date de fin doit suivre la date de début.' : x.imageUrl && !/^https?:\/\//.test(x.imageUrl) ? 'L’adresse de l’image doit commencer par https://' : '',
      save: async x => {
        x.categoryId = Number(x.categoryId);
        if (c) await Api.put('/api/v1/admin/challenges/' + c.id, x); else await Api.post('/api/v1/admin/challenges', x);
        UI.toast(c ? 'Défi enregistré.' : 'Défi créé.');
        done();
      }
    });
  }

  async function remove(c, done) {
    if (!await UI.confirmAction({ title: 'Supprimer ce défi ?', text: '« ' + c.title + ' » sera supprimé définitivement. S’il a déjà reçu des participations, il sera archivé pour conserver l’historique.', label: 'Supprimer', danger: true })) return;
    try { await Api.del('/api/v1/admin/challenges/' + c.id); UI.toast('Défi supprimé ou archivé.'); done(); } catch (e) { UI.toast(e.message, 'bad'); }
  }

  /** Facteur d'impact et galerie, distincts de la fiche principale. */
  async function extras(c) {
    const d = UI.drawer(c.title, html`<section data-impact></section><section data-media></section>`);
    const impact = d.querySelector('[data-impact]'), media = d.querySelector('[data-media]');
    UI.load(impact, () => Promise.all([Api.get('/api/v1/admin/impact/factors', { size: 100 }), Api.get('/api/v1/challenges/' + c.id + '/impact').catch(e => { if (e.status === 404) return {}; throw e; })]), ([f, conf]) => {
      const current = conf && (conf.factor_code || conf.factorCode || conf.code) || '';
      UI.mount(impact, html`<h3>Impact écologique</h3><p class="muted">Quantité créditée à chaque preuve approuvée. Aucun impact n’est calculé tant que le facteur n’a ni valeur ni source.</p><form><div class="form-grid">
        ${UI.field({ name: 'factorCode', label: 'Facteur', type: 'select', required: true, value: current, options: f.content.map(x => [x.code, x.label + (x.factor_value == null ? ' (non documenté)' : '')]) })}
        ${UI.field({ name: 'quantity', label: 'Quantité', type: 'number', required: true, min: 0.001, step: 'any', value: conf && conf.quantity })}</div><p class="form-error" role="alert" hidden></p><div class="actions"><button class="btn" type="submit">Enregistrer l’impact</button></div></form>`);
      UI.onSubmit(impact.querySelector('form'), async v => { await Api.put('/api/v1/admin/impact/challenges/' + c.id, v); UI.toast('Impact du défi enregistré.'); });
    }, 3);
    const gallery = () => UI.load(media, () => Api.get('/api/v1/challenges/' + c.id + '/media', { size: 50 }), list => {
      const rows = list.content || list;
      UI.mount(media, html`<h3>Galerie et ressources</h3>${rows.length ? html`<ul class="files">${rows.map(m => html`<li>${ico(m.file_type === 'application/pdf' ? 'file-text' : 'image')}<div><strong>${m.caption || m.file_name}</strong><small>${m.file_name}, ${num(m.file_size / 1024)} Ko</small></div></li>`)}</ul>` : html`<p class="muted">Aucun fichier. Ajoutez une photo d’exemple ou un guide en PDF.</p>`}
        <form><div class="form-grid"><div class="field wide"><label for="mf">Fichier</label><input id="mf" type="file" accept="image/*,application/pdf" required><p class="help">Image ou PDF, 5 Mo au maximum.</p></div>${UI.field({ name: 'caption', label: 'Légende', maxlength: 500, wide: true })}</div><p class="form-error" role="alert" hidden></p><div class="actions"><button class="btn outline" type="submit">Ajouter le fichier</button></div></form>`);
      UI.onSubmit(media.querySelector('form'), async v => {
        const body = new FormData();
        body.append('file', media.querySelector('[type=file]').files[0]);
        if (v.caption) body.append('caption', v.caption);
        await Api.post('/api/v1/admin/challenges/' + c.id + '/media', body);
        UI.toast('Fichier ajouté.');
        gallery();
      });
    }, 3);
    gallery();
  }
})();
