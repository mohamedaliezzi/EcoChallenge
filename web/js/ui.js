// Composants réutilisables : gabarits sûrs, tableaux paginés, fenêtres, panneaux, messages.
(function () {
  const ENT = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
  const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ENT[c]);
  function Raw(s) { this.s = s; }
  const raw = s => new Raw(s);
  const toHtml = v => Array.isArray(v) ? v.map(toHtml).join('') : v instanceof Raw ? v.s : v === false || v == null ? '' : esc(v);
  /** Gabarit HTML : toute valeur insérée est échappée, sauf un autre gabarit ou raw(). */
  function html(parts, ...values) {
    return raw(parts.reduce((out, p, i) => out + toHtml(values[i - 1]) + p));
  }
  const ico = name => raw(icon(name));
  const mount = (el, tpl) => { el.innerHTML = toHtml(tpl); drawContours(el); return el; };

  /* --- Formats --- */
  const NUM = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 2 });
  const num = n => NUM.format(Number(n || 0));
  const plural = (n, one, many) => num(n) + ' ' + (Math.abs(n) >= 2 ? many || one + 's' : one);
  function toDate(s) {
    if (Array.isArray(s)) return new Date(s[0], s[1] - 1, s[2], s[3] || 0, s[4] || 0);
    const t = String(s);
    return new Date(t.length === 10 ? t + 'T00:00:00' : t.replace(' ', 'T'));
  }
  const date = s => s ? toDate(s).toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', year: 'numeric' }) : '';
  const dateTime = s => s ? toDate(s).toLocaleString('fr-FR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) : '';
  function ago(s) {
    const min = Math.max(0, Math.round((Date.now() - toDate(s)) / 60000));
    if (min < 1) return 'à l’instant';
    if (min < 60) return 'il y a ' + min + ' min';
    if (min < 1440) return 'il y a ' + Math.round(min / 60) + ' h';
    return 'il y a ' + plural(Math.round(min / 1440), 'jour');
  }
  const initials = name => String(name || '?').trim().split(/\s+/).slice(0, 2).map(w => w[0]).join('').toUpperCase();
  /** 'kgCO2e/km' × quantité : le total s'exprime en 'kg CO₂e'. */
  const impactUnit = (u, total = true) => (total ? String(u || '').split('/')[0] : String(u || '')).replace('kgCO2e', 'kg CO₂e');

  /* --- Vocabulaire --- */
  const LABELS = {
    PENDING: ['En attente', 'warn', 'clock'], APPROVED: ['Approuvée', 'ok', 'check'], REJECTED: ['Refusée', 'bad', 'x'],
    ACTIVE: ['Publié', 'ok', 'check'], DRAFT: ['Brouillon', '', 'pencil'], INACTIVE: ['Suspendu', 'warn', 'ban'], ARCHIVED: ['Archivé', '', 'archive'],
    ACCEPTED: ['Acceptée', 'ok', 'check'], DECLINED: ['Déclinée', 'bad', 'x'], CANCELLED: ['Annulée', '', 'x'],
    GRANTED: ['Attribuée', 'ok', 'check'], REQUESTED: ['Demandée', 'warn', 'clock']
  };
  const tag = (label, tone, ic) => html`<span class="tag ${tone || ''}">${ic ? ico(ic) : ''}${label}</span>`;
  const status = s => tag(...(LABELS[s] || [s]));
  const DIFFICULTY = { EASY: 'Facile', MEDIUM: 'Intermédiaire', HARD: 'Difficile' };
  const ROLES = { ADMIN: 'Administrateur', MODERATOR: 'Modérateur', PARTICIPANT: 'Participant' };
  /** Rôle le plus élevé d'un compte. */
  const mainRole = roles => ['ADMIN', 'MODERATOR', 'PARTICIPANT'].find(r => (roles || []).includes(r)) || 'PARTICIPANT';

  /* --- États --- */
  const empty = (title, text, action) => html`<div class="state">${ico('sprout')}<h3>${title}</h3><p>${text || ''}</p>${action || ''}</div>`;
  const skeleton = n => html`<div class="skeleton" role="status"><span class="sr-only">Chargement…</span>${Array.from({ length: n || 5 }, () => html`<i></i>`)}</div>`;
  function errorState(el, err, retry) {
    mount(el, html`<div class="state error" role="alert">${ico(err.offline ? 'wifi-off' : 'triangle-alert')}<h3>${err.offline ? 'Serveur injoignable' : 'Chargement impossible'}</h3><p>${err.message}</p><button class="btn outline" type="button" data-retry>${ico('refresh-cw')}Réessayer</button></div>`);
    el.querySelector('[data-retry]').onclick = retry;
  }
  /** Affiche un squelette, puis le résultat ou une erreur avec reprise. */
  async function load(el, fetcher, render, rows) {
    const id = el.loadId = (el.loadId || 0) + 1;
    mount(el, skeleton(rows));
    try {
      const data = await fetcher();
      if (el.loadId === id && el.isConnected) await render(data);
    } catch (err) {
      if (el.loadId === id && el.isConnected && err.status !== 401) errorState(el, err, () => load(el, fetcher, render, rows));
    }
  }

  function toast(message, tone) {
    const box = document.getElementById('toasts');
    const t = document.createElement('div');
    t.className = 'toast ' + (tone || 'ok');
    t.innerHTML = icon(tone === 'bad' ? 'triangle-alert' : 'circle-check') + '<span>' + esc(message) + '</span>';
    box.replaceChildren(t);
    setTimeout(() => t.remove(), tone === 'bad' ? 7000 : 4000);
  }

  /* --- Fenêtre et panneau latéral, sur l'élément natif <dialog> --- */
  function openDialog(kind, title, content) {
    const d = document.createElement('dialog');
    d.className = kind;
    d.setAttribute('aria-label', title);
    mount(d, html`<div class="dialog-head"><h2>${title}</h2><button type="button" class="icon-btn" data-close aria-label="Fermer">${ico('x')}</button></div><div class="dialog-body">${content}</div>`);
    d.addEventListener('click', e => { if (e.target === d || e.target.closest('[data-close]')) d.close(); });
    d.addEventListener('close', () => d.remove());
    document.body.append(d);
    d.showModal();
    return d;
  }
  const modal = (title, content) => openDialog('modal', title, content);
  const drawer = (title, content) => openDialog('drawer', title, content);

  /** Confirmation explicite d'une action sensible. */
  function confirmAction({ title, text, label, danger }) {
    return new Promise(resolve => {
      const d = modal(title, html`<p class="lead">${text}</p><div class="actions"><button type="button" class="btn outline" data-close>Annuler</button><button type="button" class="btn ${danger ? 'danger' : ''}" data-ok>${label}</button></div>`);
      let ok = false;
      d.querySelector('[data-ok]').onclick = () => { ok = true; d.close(); };
      d.addEventListener('close', () => resolve(ok));
    });
  }

  /* --- Formulaires --- */
  let uid = 0;
  /** Champ étiqueté. type : text, number, date, email, password, textarea, select, switch. */
  function field(f) {
    const id = 'f' + (++uid);
    const v = f.value == null ? '' : f.value;
    const attrs = raw(['required', 'min', 'max', 'minlength', 'maxlength', 'placeholder', 'step', 'autocomplete']
      .filter(a => f[a] !== undefined && f[a] !== false).map(a => f[a] === true ? a : a + '="' + esc(f[a]) + '"').join(' ')
      + (f.help ? ' aria-describedby="' + id + 'h"' : ''));
    if (f.type === 'switch') {
      return html`<label class="switch ${f.wide ? 'wide' : ''}"><input type="checkbox" name="${f.name}" ${v ? raw('checked') : ''}><i></i><span>${f.label}</span></label>`;
    }
    const input = f.type === 'textarea' ? html`<textarea id="${id}" name="${f.name}" rows="${f.rows || 3}" ${attrs}>${v}</textarea>`
      : f.type === 'select' ? html`<select id="${id}" name="${f.name}" ${attrs}>${f.options.map(([k, l]) => html`<option value="${k}" ${String(k) === String(v) ? raw('selected') : ''}>${l}</option>`)}</select>`
      : html`<input id="${id}" name="${f.name}" type="${f.type || 'text'}" value="${v}" ${attrs}>`;
    return html`<div class="field ${f.wide ? 'wide' : ''}"><label for="${id}">${f.label}${f.required ? '' : html` <small>facultatif</small>`}</label>${input}${f.help ? html`<p class="help" id="${id}h">${f.help}</p>` : ''}</div>`;
  }
  /** Lit un formulaire : nombres convertis, champs vides à null, interrupteurs en booléens. */
  function values(form) {
    const out = {};
    for (const el of form.elements) {
      if (!el.name) continue;
      if (el.type === 'checkbox') out[el.name] = el.checked;
      else if (el.value.trim() === '') out[el.name] = null;
      else out[el.name] = el.type === 'number' ? Number(el.value) : el.value.trim();
    }
    return out;
  }
  /** Envoi d'un formulaire : validation, bouton occupé, erreur affichée au-dessus des actions. */
  function onSubmit(form, handler) {
    form.addEventListener('submit', async e => {
      e.preventDefault();
      const button = e.submitter || form.querySelector('[type=submit]');
      const box = form.querySelector('.form-error');
      box.hidden = true;
      button.disabled = true;
      try { await handler(values(form)); }
      catch (err) { box.textContent = err.message; box.hidden = false; }
      finally { button.disabled = false; }
    });
  }
  function formDialog({ title, fields, submit, check, save, intro }) {
    const d = modal(title, html`${intro ? html`<p class="lead">${intro}</p>` : ''}<form><div class="form-grid">${fields.map(field)}</div><p class="form-error" role="alert" hidden></p><div class="actions"><button type="button" class="btn outline" data-close>Annuler</button><button class="btn" type="submit">${submit || 'Enregistrer'}</button></div></form>`);
    onSubmit(d.querySelector('form'), async v => {
      const problem = check && check(v);
      if (problem) throw new Error(problem);
      await save(v);
      d.close();
    });
    return d;
  }

  /* --- Onglets --- */
  function tabs(el, items, start) {
    mount(el, html`<div class="tabs" role="tablist">${items.map((t, i) => html`<button type="button" role="tab" data-i="${i}">${t.label}</button>`)}</div><div class="tab-panel" role="tabpanel"></div>`);
    const buttons = [...el.querySelectorAll('[role=tab]')];
    const show = i => {
      buttons.forEach((b, k) => { b.setAttribute('aria-selected', k === i); b.tabIndex = k === i ? 0 : -1; });
      const panel = document.createElement('div');
      panel.className = 'tab-panel';
      panel.setAttribute('role', 'tabpanel');
      el.lastElementChild.replaceWith(panel);
      items[i].render(panel);
    };
    buttons.forEach((b, i) => { b.onclick = () => show(i); });
    el.querySelector('.tabs').addEventListener('keydown', e => {
      const d = { ArrowRight: 1, ArrowLeft: -1 }[e.key];
      if (!d) return;
      const i = (buttons.indexOf(document.activeElement) + d + buttons.length) % buttons.length;
      buttons[i].focus(); show(i);
    });
    show(start || 0);
  }
  /** Choix unique compact (période, statut…). */
  const segmented = (name, options, current) => html`<div class="segmented" role="group" aria-label="${name}">${options.map(([k, l]) => html`<button type="button" data-seg="${k}" aria-pressed="${k === current}">${l}</button>`)}</div>`;
  function onSegment(root, handler) {
    const box = root.querySelector('.segmented');
    box.onclick = e => {
      const b = e.target.closest('[data-seg]');
      if (!b) return;
      box.querySelectorAll('[data-seg]').forEach(x => x.setAttribute('aria-pressed', x === b));
      handler(b.dataset.seg);
    };
  }

  /**
   * Tableau paginé par le serveur.
   * columns : { label, cell(row), sort, className } ; filters : { name, label, options } ou { name, search }.
   * fetch({ page, size, sort, ...filtres }) renvoie { content, totalElements, totalPages }.
   */
  function table(el, cfg) {
    const state = { page: 0, size: 15, sort: cfg.sort, filters: Object.assign({}, cfg.values) };
    mount(el, html`${cfg.filters ? html`<form class="toolbar" role="search">${cfg.filters.map(f => f.search
      ? html`<div class="search">${ico('search')}<input type="search" name="${f.name}" aria-label="${f.search}" placeholder="${f.search}" value="${state.filters[f.name] || ''}"></div>`
      : html`<label class="filter"><span>${f.label}</span><select name="${f.name}"><option value="">${f.all || 'Tous'}</option>${f.options.map(([k, l]) => html`<option value="${k}" ${state.filters[f.name] === k ? raw('selected') : ''}>${l}</option>`)}</select></label>`)}</form>` : ''}<div class="card table-card"><div class="table-body"></div></div>`);
    const body = el.querySelector('.table-body');
    const form = el.querySelector('.toolbar');
    let rows = [];

    const refresh = () => load(body, () => cfg.fetch(Object.assign({ page: state.page, size: state.size, sort: state.sort }, state.filters)), data => {
      if (!data.content.length && state.page > 0) { state.page = Math.max(0, data.totalPages - 1); return refresh(); }
      rows = data.content;
      if (!rows.length) {
        const filtered = Object.values(state.filters).some(Boolean);
        return mount(body, filtered ? empty('Aucun résultat', 'Modifiez la recherche ou les filtres.') : empty(cfg.empty[0], cfg.empty[1]));
      }
      const [key, dir] = (state.sort || '').split(',');
      mount(body, html`<div class="table-scroll" tabindex="0" role="region" aria-label="${cfg.label}"><table><thead><tr>${cfg.columns.map(c => html`<th scope="col" class="${c.className || ''}" ${c.sort === key && key ? raw('aria-sort="' + (dir === 'asc' ? 'ascending' : 'descending') + '"') : ''}>${c.sort ? html`<button type="button" data-sort="${c.sort}">${c.label}${ico(c.sort === key ? (dir === 'asc' ? 'chevron-up' : 'chevron-down') : 'arrow-up-down')}</button>` : c.label || html`<span class="sr-only">Actions</span>`}</th>`)}</tr></thead><tbody>${rows.map((r, i) => html`<tr data-row="${i}">${cfg.columns.map(c => html`<td class="${c.className || ''}" data-label="${c.label || ''}">${c.cell(r)}</td>`)}</tr>`)}</tbody></table></div>
        <div class="pager"><p>${data.page * data.size + 1} à ${data.page * data.size + rows.length} sur ${num(data.totalElements)}</p><div><button type="button" class="btn outline small" data-page="-1" ${data.page === 0 ? raw('disabled') : ''}>${ico('chevron-left')}Précédent</button><button type="button" class="btn outline small" data-page="1" ${data.page + 1 >= data.totalPages ? raw('disabled') : ''}>Suivant${ico('chevron-right')}</button></div></div>`);
    });

    body.addEventListener('click', e => {
      const sort = e.target.closest('[data-sort]');
      if (sort) {
        const [key, dir] = (state.sort || '').split(',');
        state.sort = sort.dataset.sort + ',' + (key === sort.dataset.sort && dir === 'asc' ? 'desc' : 'asc');
        state.page = 0;
        return refresh();
      }
      const page = e.target.closest('[data-page]');
      if (page) { state.page += Number(page.dataset.page); return refresh(); }
      const action = e.target.closest('[data-do]');
      const tr = e.target.closest('[data-row]');
      if (action && tr) cfg.actions[action.dataset.do](rows[tr.dataset.row], refresh);
    });
    if (form) {
      let timer;
      const apply = () => { new FormData(form).forEach((v, k) => { state.filters[k] = v.trim(); }); state.page = 0; refresh(); };
      form.addEventListener('submit', e => { e.preventDefault(); apply(); });
      form.addEventListener('change', e => { if (e.target.tagName === 'SELECT') apply(); });
      form.addEventListener('input', e => { if (e.target.type === 'search') { clearTimeout(timer); timer = setTimeout(apply, 300); } });
    }
    refresh();
    return { refresh };
  }
  const rowButton = (action, label, ic, tone) => html`<button type="button" class="icon-btn ${tone || ''}" data-do="${action}" aria-label="${label}" title="${label}">${ico(ic)}</button>`;

  window.UI = { html, raw, ico, mount, esc, num, plural, date, dateTime, ago, toDate, initials, impactUnit, tag, status, DIFFICULTY, ROLES, mainRole,
    empty, skeleton, load, toast, modal, drawer, confirmAction, field, values, onSubmit, formDialog, tabs, segmented, onSegment, table, rowButton };
  window.Pages = {};
})();
