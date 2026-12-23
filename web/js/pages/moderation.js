(function () {
  const { html, raw, ico, mount } = UI;
  const REASONS = ['La photo est floue ou trop sombre.', 'La preuve ne correspond pas au défi.', 'L’action n’est pas visible sur la photo.', 'Cette preuve a déjà été utilisée.'];
  let status, q, list, index, page, pages, total, root, blobUrl;

  Pages.moderation = {
    title: 'Modération',
    render(el) {
      status = 'PENDING'; q = ''; page = 0;
      root = mount(el, html`<div class="toolbar">${UI.segmented('Statut', [['PENDING', 'En attente'], ['APPROVED', 'Approuvées'], ['REJECTED', 'Refusées']], status)}
          <div class="search">${ico('search')}<input type="search" aria-label="Rechercher un participant ou un défi" placeholder="Participant ou défi"></div></div>
        <div class="review card"><div class="queue" aria-label="File de modération"></div><div class="review-detail" tabindex="-1" aria-live="polite"></div></div>`);
      UI.onSegment(el, s => { status = s; page = 0; refresh(); });
      let timer;
      el.querySelector('input').oninput = e => { clearTimeout(timer); timer = setTimeout(() => { q = e.target.value.trim(); page = 0; refresh(); }, 300); };
      root.querySelector('.queue').onclick = e => {
        const item = e.target.closest('[data-i]');
        if (item) { select(Number(item.dataset.i)); root.querySelector('.review').classList.add('open'); return; }
        const p = e.target.closest('[data-page]');
        if (p) { page += Number(p.dataset.page); refresh(); }
      };
      document.addEventListener('keydown', keys);
      refresh();
    },
    leave() { document.removeEventListener('keydown', keys); release(); }
  };

  function release() { if (blobUrl) URL.revokeObjectURL(blobUrl); blobUrl = null; }

  function refresh(keep) {
    const queue = root.querySelector('.queue');
    mount(root.querySelector('.review-detail'), '');
    return UI.load(queue, () => Api.get('/api/v1/admin/moderation/search', { status, q, page, size: 20 }), data => {
      if (!data.content.length && page > 0) { page--; return refresh(keep); }
      list = data.content; pages = data.totalPages; total = data.totalElements;
      if (status === 'PENDING' && !q) App.setPending(total);
      if (!list.length) {
        mount(queue, '');
        root.querySelector('.review').classList.add('is-empty');
        return mount(root.querySelector('.review-detail'), q ? UI.empty('Aucun résultat', 'Essayez un autre nom ou un autre défi.')
          : status === 'PENDING' ? UI.empty('Tout est traité', 'Aucune preuve n’attend de décision.') : UI.empty('Rien à afficher', 'Aucune décision de ce type pour le moment.'));
      }
      root.querySelector('.review').classList.remove('is-empty');
      select(Math.min(keep || 0, list.length - 1));
    }, 6);
  }

  function drawQueue() {
    mount(root.querySelector('.queue'), html`<ol>${list.map((p, i) => html`<li><button type="button" data-i="${i}" aria-current="${i === index}"><span class="avatar">${UI.initials(p.userFullName)}</span><span><strong>${p.challengeTitle}</strong><small>${p.userFullName}, ${UI.ago(p.submittedAt)}</small></span></button></li>`)}</ol>
      ${pages > 1 ? html`<div class="pager"><p>Page ${page + 1} sur ${pages}</p><div><button type="button" class="icon-btn" data-page="-1" aria-label="Page précédente" ${page ? '' : raw('disabled')}>${ico('chevron-left')}</button><button type="button" class="icon-btn" data-page="1" aria-label="Page suivante" ${page + 1 < pages ? '' : raw('disabled')}>${ico('chevron-right')}</button></div></div>` : ''}`);
    const current = root.querySelector('.queue [aria-current=true]');
    if (current) current.scrollIntoView({ block: 'nearest' });
  }

  async function select(i) {
    index = i;
    drawQueue();
    release();
    const p = list[i];
    const el = root.querySelector('.review-detail');
    mount(el, html`<button type="button" class="link back" data-back>${ico('chevron-left')}Retour à la file</button>
      <header><div><h2>${p.challengeTitle}</h2><p class="muted">${p.userFullName}, envoyée le ${UI.dateTime(p.submittedAt)}</p></div>${UI.status(p.status)}</header>
      <div class="proof" data-proof>${p.media.length ? '' : UI.empty('Aucun fichier joint', 'Le participant n’a envoyé qu’une description.')}</div>
      ${p.media.length > 1 ? html`<div class="thumbs">${p.media.map((m, k) => html`<button type="button" class="btn outline small" data-media="${k}">${ico(m.fileType === 'application/pdf' ? 'file-text' : 'image')}Fichier ${k + 1}</button>`)}</div>` : ''}
      <div class="facts"><div><h3>Ce que dit le participant</h3><p>${p.description || 'Aucune description.'}</p></div><div><h3>Consignes du défi</h3><p data-rules class="pre">Chargement…</p></div></div>
      ${p.status === 'PENDING' ? html`<form class="decision"><label for="comment">Message au participant</label><textarea id="comment" name="comment" rows="2" maxlength="1000" placeholder="Obligatoire en cas de refus"></textarea>
          <div class="chips">${REASONS.map(r => html`<button type="button" class="chip" data-reason="${r}">${r}</button>`)}</div>
          <p class="form-error" role="alert" hidden></p>
          <div class="actions"><p class="keys"><kbd>A</kbd> approuver <kbd>R</kbd> refuser <kbd>J</kbd> <kbd>K</kbd> naviguer</p><button type="button" class="btn danger" data-decide="reject">${ico('x')}Refuser</button><button type="button" class="btn" data-decide="approve">${ico('check')}Approuver, ${UI.plural(p.challengePoints, 'point')}</button></div></form>`
        : html`<div class="verdict ${p.status}"><h3>${p.status === 'APPROVED' ? 'Approuvée' : 'Refusée'}${p.reviewerName ? ' par ' + p.reviewerName : ''}, le ${UI.dateTime(p.reviewedAt)}</h3><p>${p.reviewComment || 'Aucun commentaire.'}</p>${p.status === 'APPROVED' ? html`<p class="gold">${UI.plural(p.pointsAwarded, 'point attribué', 'points attribués')}</p>` : ''}</div>`}`);
    el.onclick = e => {
      if (e.target.closest('[data-back]')) return root.querySelector('.review').classList.remove('open');
      const media = e.target.closest('[data-media]');
      if (media) return showProof(p, Number(media.dataset.media));
      const reason = e.target.closest('[data-reason]');
      if (reason) { const t = el.querySelector('textarea'); t.value = reason.dataset.reason; t.focus(); return; }
      const d = e.target.closest('[data-decide]');
      if (d) decide(d.dataset.decide);
    };
    const form = el.querySelector('form');
    if (form) form.onsubmit = e => e.preventDefault();
    if (p.media.length) showProof(p, 0);
    Api.get('/api/v1/challenges/' + p.challengeId).then(c => {
      const rules = el.querySelector('[data-rules]');
      if (list[index] === p && rules) rules.textContent = c.instructions || c.description;
    }).catch(() => { const r = el.querySelector('[data-rules]'); if (r) r.textContent = 'Consignes indisponibles.'; });
  }

  async function showProof(p, k) {
    const m = p.media[k];
    const box = root.querySelector('[data-proof]');
    await UI.load(box, () => Api.blob(m.url), blob => {
      if (list[index] !== p) return;
      release();
      const url = blobUrl = URL.createObjectURL(blob);
      const view = blob.type.startsWith('image/') ? html`<img src="${url}" alt="Preuve envoyée par ${p.userFullName}">`
        : blob.type === 'application/pdf' ? html`<iframe src="${url}" title="Preuve envoyée par ${p.userFullName}"></iframe>`
        : UI.empty('Aperçu indisponible', 'Téléchargez le fichier pour l’examiner.');
      mount(box, html`${view}<a class="btn outline small" href="${url}" download="${m.fileName}">${ico('download')}Télécharger</a>`);
    }, 3);
  }

  let busy = false;
  async function decide(action) {
    const p = list[index];
    const el = root.querySelector('.review-detail');
    const box = el.querySelector('.form-error'), text = el.querySelector('textarea');
    if (busy || !text) return;
    const comment = text.value.trim();
    if (action === 'reject' && !comment) {
      box.textContent = 'Indiquez le motif du refus : le participant le recevra dans sa notification.';
      box.hidden = false;
      return text.focus();
    }
    busy = true;
    el.querySelectorAll('[data-decide]').forEach(b => { b.disabled = true; });
    try {
      await Api.post('/api/v1/admin/moderation/' + p.id + '/' + action, { comment });
      UI.toast(action === 'approve' ? 'Preuve approuvée. ' + UI.plural(p.challengePoints, 'point attribué', 'points attribués') + '.' : 'Preuve refusée. Le participant est prévenu.');
      root.querySelector('.review').classList.remove('open');
      await refresh(index);
    } catch (err) {
      box.textContent = err.message; box.hidden = false;
      el.querySelectorAll('[data-decide]').forEach(b => { b.disabled = false; });
    } finally { busy = false; }
  }

  function keys(e) {
    if (e.ctrlKey || e.metaKey || e.altKey || /INPUT|TEXTAREA|SELECT/.test(e.target.tagName) || document.querySelector('dialog[open]') || !list || !list.length) return;
    const k = e.key.toLowerCase();
    if (k === 'j' && index < list.length - 1) select(index + 1);
    else if (k === 'k' && index > 0) select(index - 1);
    else if (status === 'PENDING' && k === 'a') decide('approve');
    else if (status === 'PENDING' && k === 'r') { e.preventDefault(); root.querySelector('textarea').focus(); }
  }
})();
