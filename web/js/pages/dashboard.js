(function () {
  const { html, ico, mount, num, plural } = UI;
  const PERIODS = [['week', '7 jours'], ['month', '30 jours'], ['all', '12 mois']];
  let period = 'month';

  Pages.dashboard = {
    title: 'Tableau de bord',
    render(el) {
      mount(el, html`<div data-top></div>
        <section><div class="section-head"><h2>Activité</h2>${UI.segmented('Période', PERIODS, period)}</div><div data-period></div></section>
        <section data-recent></section>`);
      UI.load(el.querySelector('[data-top]'), () => Promise.all([
        Api.get('/api/v1/admin/dashboard'),
        Api.get('/api/v1/admin/moderation/search', { status: 'PENDING', size: 1 })
      ]), ([d, queue]) => { top(el.querySelector('[data-top]'), d, queue.content[0]); recent(el.querySelector('[data-recent]'), d); }, 4);
      const box = el.querySelector('[data-period]');
      const show = () => UI.load(box, () => Api.get('/api/v1/admin/analytics', { period }), a => activity(box, a), 5);
      UI.onSegment(el, p => { period = p; show(); });
      show();
    }
  };

  function top(el, d, oldest) {
    const n = d.pendingParticipations;
    mount(el, html`<div class="hero">
        <canvas data-contours="Modération ${n}" data-focus=".86,.42"></canvas>
        <div class="hero-text"><h2>${n ? plural(n, 'preuve attend', 'preuves attendent') + ' une décision' : 'La file de modération est vide'}</h2>
        <p>${oldest ? html`La plus ancienne a été envoyée ${UI.ago(oldest.submittedAt)} par ${oldest.userFullName} pour « ${oldest.challengeTitle} ».` : 'Chaque preuve envoyée a reçu une réponse. Les prochaines apparaîtront ici.'}</p>
        <a class="btn" href="#moderation">${ico('shield-check')}${n ? 'Commencer la modération' : 'Voir l’historique'}</a></div>
      </div>
      <dl class="kpis card">
        <div><dt>Comptes inscrits</dt><dd>${num(d.users)}</dd></div>
        <div><dt>Défis créés</dt><dd>${num(d.challenges)}</dd></div>
        <div><dt>Actions validées</dt><dd>${num(d.approvedParticipations)}</dd></div>
        <div class="gold"><dt>Points distribués</dt><dd>${num(d.pointsDistributed)}</dd></div>
      </dl>`);
  }

  function activity(el, a) {
    mount(el, html`<div class="split"><div class="card"><h3>Preuves envoyées et approuvées</h3><div data-chart></div></div>
      <div class="card"><h3>Participations par catégorie</h3>${a.byCategory.length ? Charts.bars(a.byCategory.map(c => ({ label: c.category, value: c.participations }))) : html`<p class="muted">Aucune participation sur cette période.</p>`}</div></div>`);
    Charts.timeline(el.querySelector('[data-chart]'), a.timeline, a.period);
  }

  function recent(el, d) {
    mount(el, html`<div class="section-head"><h2>Dernières participations</h2></div><div class="card">${d.recentParticipations.length
      ? html`<ul class="feed">${d.recentParticipations.slice(0, 6).map(p => html`<li><span class="avatar">${UI.initials(p.user_name)}</span><div><strong>${p.challenge_title}</strong><p>${p.user_name}, ${UI.ago(p.submitted_at)}</p></div>${UI.status(p.status)}</li>`)}</ul>`
      : UI.empty('Aucune participation', 'Les premières preuves envoyées depuis l’application s’afficheront ici.')}</div>`);
  }
})();
