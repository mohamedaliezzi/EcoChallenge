(function () {
  const { html, mount, num, plural } = UI;
  let period = 'month';
  Pages.analytics = {
    title: 'Analyses',
    render(el) {
      mount(el, html`<div class="toolbar">${UI.segmented('Période', [['week', '7 jours'], ['month', '30 jours'], ['all', 'Depuis le début']], period)}</div><div data-body></div>`);
      const box = el.querySelector('[data-body]');
      const show = () => UI.load(box, () => Api.get('/api/v1/admin/analytics', { period }), a => draw(box, a), 8);
      UI.onSegment(el, p => { period = p; show(); });
      show();
    }
  };
  function draw(el, a) {
    const by = Object.fromEntries(a.byStatus.map(s => [s.status, Number(s.total)]));
    const ok = by.APPROVED || 0, bad = by.REJECTED || 0, wait = by.PENDING || 0, all = ok + bad + wait, decided = ok + bad;
    const pct = n => (all ? n / all * 100 : 0).toFixed(1);
    mount(el, html`<dl class="kpis card"><div><dt>Preuves envoyées</dt><dd>${num(a.submissions)}</dd></div><div><dt>Participants actifs</dt><dd>${num(a.activeUsers)}</dd></div><div><dt>Nouveaux comptes</dt><dd>${num(a.newUsers)}</dd></div><div class="gold"><dt>Points gagnés</dt><dd>${num(a.pointsEarned)}</dd></div></dl>
      <div class="card"><h3>${a.timeline.unit === 'month' ? 'Évolution sur douze mois' : 'Évolution quotidienne'}</h3><div data-chart></div></div>
      <div class="split even"><div class="card"><h3>Décisions de modération</h3>
          ${all ? html`<p class="big-number">${decided ? num(Math.round(ok / decided * 1000) / 10) + ' %' : 'Aucune décision'}<small>${decided ? 'des preuves examinées sont approuvées' : 'sur cette période'}</small></p>
          <div class="stack" role="img" aria-label="${plural(ok, 'approuvée')}, ${plural(bad, 'refusée')}, ${wait} en attente"><i class="ok" style="flex-grow:${UI.raw(pct(ok))}"></i><i class="bad" style="flex-grow:${UI.raw(pct(bad))}"></i><i class="warn" style="flex-grow:${UI.raw(pct(wait))}"></i></div>
          <ul class="stack-legend"><li>${UI.status('APPROVED')} ${num(ok)}</li><li>${UI.status('REJECTED')} ${num(bad)}</li><li>${UI.status('PENDING')} ${num(wait)}</li></ul>` : html`<p class="muted">Aucune preuve envoyée sur cette période.</p>`}</div>
        <div class="card"><h3>Défis les plus suivis</h3>${a.topChallenges.length ? Charts.bars(a.topChallenges.map(c => ({ label: c.title, value: c.participations, note: 'dont ' + plural(Number(c.approved), 'approuvée') }))) : html`<p class="muted">Aucune participation sur cette période.</p>`}</div></div>
      <div class="card"><h3>Impact écologique validé</h3>${a.impact.length ? html`<ul class="impact">${a.impact.map(i => html`<li><strong>${num(i.total_value)} <small>${UI.impactUnit(i.unit)}</small></strong><span>${i.label}</span><small>${plural(i.calculations, 'calcul')}</small></li>`)}</ul>` : html`<p class="muted">Aucun calcul sur cette période. Un impact apparaît lorsqu’une preuve est approuvée pour un défi relié à un facteur documenté dans <a href="#settings">Paramètres</a>.</p>`}</div>
      <details class="card method"><summary>Comment ces chiffres sont calculés</summary><dl>
        <dt>Preuves envoyées</dt><dd>Participations dont la date d’envoi tombe dans la période.</dd><dt>Participants actifs</dt><dd>Personnes différentes ayant envoyé au moins une preuve dans la période.</dd>
        <dt>Points gagnés</dt><dd>Somme des gains enregistrés dans l’historique des points, sans les échanges ni les ajouts manuels.</dd><dt>Taux d’approbation</dt><dd>Preuves approuvées divisées par les preuves examinées. Les preuves en attente ne sont pas comptées.</dd>
        <dt>Impact</dt><dd>Quantité du défi multipliée par la valeur du facteur au moment de l’approbation. Une modification ultérieure du facteur ne change pas l’historique.</dd></dl></details>`);
    Charts.timeline(el.querySelector('[data-chart]'), a.timeline, a.period);
  }
})();
