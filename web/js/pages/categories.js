(function () {
  const { html, ico, num } = UI;
  const ICONS = [['recycle', 'Recyclage'], ['bolt', 'Énergie'], ['bike', 'Transport'], ['water', 'Eau'], ['leaf', 'Feuille'], ['tree', 'Biodiversité'], ['food', 'Alimentation'], ['sprout', 'Jardin'], ['star', 'Autre']];

  Pages.categories = {
    title: 'Catégories',
    actions: () => Api.isAdmin() ? html`<button type="button" class="btn" data-new>${ico('plus')}Nouvelle catégorie</button>` : '',
    render(el) {
      const show = () => UI.load(el, () => Promise.all([Api.get('/api/v1/categories'), Api.get('/api/challenges')]), ([cats, challenges]) => {
        const add = document.querySelector('[data-new]');
        if (add) add.onclick = () => form(null, cats, show);
        if (!cats.length) return UI.mount(el, UI.empty('Aucune catégorie', 'Les défis sont rangés par catégorie : commencez par en créer une.'));
        UI.mount(el, html`<p class="muted intro">Les catégories s’affichent dans cet ordre dans l’application et sur le site.</p><ol class="ordered card">${cats.map((c, i) => html`<li data-id="${c.id}"><span class="cat">${UI.raw(categoryIcon(c.icon))}</span><div><strong>${c.name}</strong><small>${c.description || 'Sans description'}</small></div><span class="count">${UI.plural(challenges.filter(x => x.categoryId === c.id).length, 'défi')}</span>
          ${Api.isAdmin() ? html`<div class="row-actions"><button type="button" class="icon-btn" data-move="-1" aria-label="Monter ${c.name}" ${i ? '' : UI.raw('disabled')}>${ico('chevron-up')}</button><button type="button" class="icon-btn" data-move="1" aria-label="Descendre ${c.name}" ${i < cats.length - 1 ? '' : UI.raw('disabled')}>${ico('chevron-down')}</button><button type="button" class="icon-btn" data-edit aria-label="Modifier ${c.name}">${ico('pencil')}</button><button type="button" class="icon-btn bad" data-del aria-label="Supprimer ${c.name}">${ico('trash-2')}</button></div>` : ''}</li>`)}</ol>`);
        el.querySelector('ol').onclick = async e => {
          const li = e.target.closest('li'), b = e.target.closest('button');
          if (!b) return;
          const i = cats.findIndex(c => c.id === Number(li.dataset.id)), c = cats[i];
          if (b.dataset.move) return move(cats, i, i + Number(b.dataset.move), show);
          if (b.hasAttribute('data-edit')) return form(c, cats, show);
          if (!await UI.confirmAction({ title: 'Supprimer cette catégorie ?', text: '« ' + c.name + ' » sera supprimée. Une catégorie qui contient des défis ne peut pas être supprimée.', label: 'Supprimer', danger: true })) return;
          try { await Api.del('/api/v1/admin/categories/' + c.id); UI.toast('Catégorie supprimée.'); show(); } catch (err) { UI.toast(err.message, 'bad'); }
        };
      });
      show();
    }
  };

  const save = (c, sortOrder) => Api.put('/api/v1/admin/categories/' + c.id, { name: c.name, description: c.description, icon: c.icon, sortOrder });
  async function move(cats, from, to, done) {
    const order = cats.slice();
    order.splice(to, 0, order.splice(from, 1)[0]);
    try {
      for (let i = 0; i < order.length; i++) if (order[i].sortOrder !== (i + 1) * 10) await save(order[i], (i + 1) * 10);
    } catch (e) { UI.toast(e.message, 'bad'); }
    done();
  }
  function form(c, cats, done) {
    const v = c || {};
    const options = ICONS.some(([k]) => k === v.icon) || !v.icon ? ICONS : [[v.icon, v.icon], ...ICONS];
    UI.formDialog({
      title: c ? 'Modifier la catégorie' : 'Nouvelle catégorie',
      fields: [{ name: 'name', label: 'Nom', value: v.name, required: true, maxlength: 100 }, { name: 'icon', label: 'Icône', type: 'select', required: true, value: v.icon || 'leaf', options },
        { name: 'description', label: 'Description', type: 'textarea', value: v.description, maxlength: 500, wide: true }],
      save: async x => {
        if (c) await Api.put('/api/v1/admin/categories/' + c.id, x);
        else await Api.post('/api/v1/admin/categories', Object.assign(x, { sortOrder: Math.max(0, ...cats.map(k => k.sortOrder)) + 10 }));
        UI.toast('Catégorie enregistrée.'); done();
      }
    });
  }
})();
