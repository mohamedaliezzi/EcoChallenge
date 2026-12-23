(function () {
  const { html, ico, mount, num } = UI;
  const TEMPLATES = [
    ['Nouveau défi', 'Un nouveau défi vous attend', 'Le défi « … » vient d’ouvrir. Consultez les consignes dans l’onglet Explorer.'],
    ['Fin proche', 'Plus que quelques jours', 'Le défi « … » se termine bientôt. Pensez à envoyer votre preuve avant l’échéance.'],
    ['Remerciement', 'Merci pour votre engagement', 'Grâce à vos actions, la communauté avance. Retrouvez votre progression dans l’onglet Impact.'],
    ['Maintenance', 'Interruption prévue', 'Le service sera indisponible le … de … à …. Vos données ne sont pas affectées.']
  ];
  Pages.notifications = {
    title: 'Notifications',
    render(el, params) {
      UI.tabs(el, [{ label: 'Envoyer', render: p => compose(p, params) }, { label: 'Historique', render: history }, { label: 'Messages du site', render: messages }], params.tab === 'messages' ? 2 : 0);
    }
  };
  async function compose(el, params) {
    UI.load(el, () => Api.get('/api/v1/teams', { size: 100, sort: 'name,asc' }), teams => {
      mount(el, html`<div class="split"><form class="card"><h3>Nouvelle annonce</h3><div class="chips" role="group" aria-label="Modèles de message">${TEMPLATES.map((t, i) => html`<button type="button" class="chip" data-t="${i}">${t[0]}</button>`)}</div>
        <div class="form-grid">${UI.field({ name: 'audience', label: 'Destinataires', type: 'select', required: true, value: params.team ? 'TEAM' : 'PARTICIPANT', options: [['PARTICIPANT', 'Tous les participants'], ['MODERATOR', 'Les modérateurs'], ['TEAM', 'Une équipe'], ['USER', 'Une personne'], ['ALL', 'Tous les comptes']] })}
          <div data-target></div>${UI.field({ name: 'title', label: 'Titre', required: true, maxlength: 200, wide: true })}${UI.field({ name: 'message', label: 'Message', type: 'textarea', rows: 4, required: true, maxlength: 1000, wide: true })}</div>
        <p class="form-error" role="alert" hidden></p><div class="actions"><button class="btn" type="submit">${ico('send')}Envoyer</button></div></form>
        <aside class="card"><h3>Aperçu dans l’application</h3><div class="preview"><span class="cat">${ico('bell')}</span><div><strong data-pt></strong><p data-pm></p><small>à l’instant</small></div></div><p class="muted">Les personnes qui ont coupé les notifications dans l’application ne reçoivent pas l’annonce.</p></aside></div>`);
      const form = el.querySelector('form'), target = el.querySelector('[data-target]');
      const preview = () => { el.querySelector('[data-pt]').textContent = form.title.value || 'Titre de l’annonce'; el.querySelector('[data-pm]').textContent = form.message.value || 'Le message apparaîtra ici.'; };
      const targets = () => {
        const a = form.audience.value;
        mount(target, a === 'TEAM' ? UI.field({ name: 'targetId', label: 'Équipe', type: 'select', required: true, value: params.team, options: teams.content.map(t => [t.id, t.name]) })
          : a === 'USER' ? html`<div class="field"><label for="person">Personne</label><input id="person" type="search" list="people" placeholder="Nom ou e-mail" autocomplete="off" required><datalist id="people"></datalist></div>` : '');
        const person = target.querySelector('#person');
        if (person) person.oninput = async () => {
          if (person.value.length < 2 || /\(no \d+\)$/.test(person.value)) return;
          try { const r = await Api.get('/api/v1/admin/users', { q: person.value, size: 8 }); mount(target.querySelector('datalist'), r.content.map(u => html`<option value="${u.full_name} (no ${u.id})">${u.email}</option>`)); } catch (e) { /* suggestions facultatives */ }
        };
      };
      form.audience.onchange = targets; form.addEventListener('input', preview); targets(); preview();
      el.querySelector('.chips').onclick = e => { const b = e.target.closest('[data-t]'); if (!b) return; form.title.value = TEMPLATES[b.dataset.t][1]; form.message.value = TEMPLATES[b.dataset.t][2]; preview(); form.message.focus(); };
      UI.onSubmit(form, async v => {
        if (v.message.includes('…')) throw new Error('Complétez les points de suspension du modèle avant l’envoi.');
        const person = target.querySelector('#person');
        if (person) { const m = person.value.match(/\(no (\d+)\)$/); if (!m) throw new Error('Choisissez une personne dans la liste proposée.'); v.targetId = m[1]; }
        const label = form.audience.selectedOptions[0].textContent;
        if (!await UI.confirmAction({ title: 'Envoyer cette annonce ?', text: 'Destinataires : ' + (person ? person.value.replace(/ \(no \d+\)$/, '') : v.audience === 'TEAM' ? form.targetId.selectedOptions[0].textContent : label.toLowerCase()) + '. Une annonce envoyée ne peut pas être rappelée.', label: 'Envoyer' })) return;
        const r = await Api.post('/api/v1/admin/notifications/broadcast', { audience: v.audience, targetId: v.targetId ? Number(v.targetId) : null, title: v.title, message: v.message });
        UI.toast(r.recipients ? 'Annonce envoyée à ' + UI.plural(r.recipients, 'personne') + '.' : 'Aucun destinataire : ces comptes sont désactivés ou ont coupé les notifications.', r.recipients ? 'ok' : 'bad');
        if (r.recipients) { form.title.value = ''; form.message.value = ''; preview(); }
      });
    });
  }
  const history = el => UI.table(el, {
    label: 'Annonces envoyées', fetch: p => Api.get('/api/v1/admin/audit', { page: p.page, size: p.size, entity: 'NOTIFICATION' }),
    empty: ['Aucune annonce', 'Les annonces envoyées s’afficheront ici.'],
    columns: [{ label: 'Annonce', className: 'main', cell: a => html`<strong>${String(a.details || '').replace(/^\w+ \(\d+\) : /, '')}</strong>` },
      { label: 'Destinataires', className: 'n', cell: a => (String(a.details).match(/\((\d+)\)/) || [])[1] || '' }, { label: 'Auteur', cell: a => a.actor_name || 'Système' }, { label: 'Date', cell: a => UI.dateTime(a.created_at) }]
  });
  const messages = el => UI.table(el, {
    label: 'Messages reçus', filters: [{ name: 'handled', label: 'Statut', options: [['false', 'À traiter'], ['true', 'Traité']] }],
    fetch: p => Api.get('/api/v1/admin/contact-messages', { page: p.page, size: p.size, handled: p.handled }),
    empty: ['Aucun message', 'Les messages du formulaire de contact du site public arriveront ici.'],
    columns: [{ label: 'Message', className: 'main', cell: m => html`<strong>${m.subject}</strong><small>${m.name}, ${m.email}</small>` }, { label: 'Reçu', cell: m => UI.dateTime(m.created_at) },
      { label: 'Statut', cell: m => m.handled ? UI.tag('Traité', 'ok', 'check') : UI.tag('À traiter', 'warn', 'clock') }, { label: '', className: 'row-actions', cell: () => html`<button type="button" class="btn outline small" data-do="open">Lire</button>` }],
    actions: { open: (m, done) => {
      const d = UI.modal(m.subject, html`<p class="muted">${m.name}, le ${UI.dateTime(m.created_at)}</p><p class="pre message">${m.message}</p>${m.handled ? html`<p class="muted">Traité par ${m.handled_by_name || 'un administrateur'}, le ${UI.dateTime(m.handled_at)}</p>` : ''}<div class="actions"><a class="btn outline" href="mailto:${encodeURIComponent(m.email)}?subject=${encodeURIComponent('Re: ' + m.subject)}">${ico('mail')}Répondre par e-mail</a><button type="button" class="btn" data-h>${m.handled ? 'Rouvrir' : 'Marquer comme traité'}</button></div>`);
      d.querySelector('[data-h]').onclick = async () => { try { await Api.patch('/api/v1/admin/contact-messages/' + m.id + '?handled=' + !m.handled); d.close(); done(); } catch (e) { UI.toast(e.message, 'bad'); } };
    } }
  });
})();
