// Graphiques SVG sans dépendance : courbe à deux séries et barres horizontales. Chaque courbe a son tableau équivalent.
(function () {
  const { html, raw, mount, num, plural } = UI;

  /** Complète les jours ou les mois sans activité par des zéros. */
  function buckets(timeline, period) {
    const map = list => new Map(list.map(r => [r.bucket, Number(r.total)]));
    const sent = map(timeline.submitted), ok = map(timeline.approved);
    const today = UI.toDate(timeline.today);
    const monthly = timeline.unit === 'month';
    const n = monthly ? 12 : period === 'week' ? 7 : 30;
    const pad = v => String(v).padStart(2, '0');
    return Array.from({ length: n }, (_, i) => {
      const d = monthly ? new Date(today.getFullYear(), today.getMonth() - (n - 1 - i), 1)
        : new Date(today.getFullYear(), today.getMonth(), today.getDate() - (n - 1 - i));
      const key = d.getFullYear() + '-' + pad(d.getMonth() + 1) + (monthly ? '' : '-' + pad(d.getDate()));
      return {
        label: monthly ? d.toLocaleDateString('fr-FR', { month: 'short' }) : d.toLocaleDateString('fr-FR', { day: 'numeric', month: 'short' }),
        full: monthly ? d.toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' }) : d.toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }),
        sent: sent.get(key) || 0, ok: ok.get(key) || 0
      };
    });
  }

  function timeline(el, data, period) {
    const pts = buckets(data, period);
    mount(el, html`<div class="legend"><span><i class="s1"></i>Preuves envoyées</span><span><i class="s2"></i>Preuves approuvées</span><button type="button" class="link" data-toggle aria-pressed="false">Voir le tableau</button></div>
      <div class="plot"></div>
      <div class="plot-table" hidden><table><thead><tr><th scope="col">Période</th><th scope="col" class="n">Envoyées</th><th scope="col" class="n">Approuvées</th></tr></thead><tbody>${pts.map(p => html`<tr><td>${p.full}</td><td class="n">${p.sent}</td><td class="n">${p.ok}</td></tr>`)}</tbody></table></div>`);
    const plot = el.querySelector('.plot'), tableBox = el.querySelector('.plot-table');
    el.querySelector('[data-toggle]').onclick = e => {
      const on = tableBox.hidden;
      tableBox.hidden = !on; plot.hidden = on;
      e.target.textContent = on ? 'Voir la courbe' : 'Voir le tableau';
      e.target.setAttribute('aria-pressed', on);
    };
    const render = () => {
      const w = plot.clientWidth, h = 240;
      if (!w) return;
      const max = Math.max(4, ...pts.map(p => Math.max(p.sent, p.ok)));
      const step = [1, 2, 5, 10, 20, 25, 50, 100, 200, 500, 1000, 5000, 10000].find(s => max / s <= 4) || Math.ceil(max / 4);
      const top = Math.ceil(max / step) * step;
      const m = { l: 34, r: 14, t: 12, b: 28 };
      const x = i => m.l + i * (w - m.l - m.r) / (pts.length - 1);
      const y = v => h - m.b - v / top * (h - m.t - m.b);
      const path = k => pts.map((p, i) => (i ? 'L' : 'M') + x(i).toFixed(1) + ' ' + y(p[k]).toFixed(1)).join('');
      const every = Math.ceil(pts.length / Math.max(2, Math.floor(w / 78)));
      let g = '';
      for (let v = 0; v <= top; v += step) g += '<line class="grid" x1="' + m.l + '" x2="' + (w - m.r) + '" y1="' + y(v) + '" y2="' + y(v) + '"/><text x="' + (m.l - 8) + '" y="' + (y(v) + 4) + '" text-anchor="end">' + num(v) + '</text>';
      pts.forEach((p, i) => { if ((pts.length - 1 - i) % every === 0) g += '<text x="' + x(i) + '" y="' + (h - 6) + '" text-anchor="' + (i === pts.length - 1 ? 'end' : 'middle') + '">' + UI.esc(p.label) + '</text>'; });
      const total = pts.reduce((s, p) => [s[0] + p.sent, s[1] + p.ok], [0, 0]);
      plot.innerHTML = '<svg width="' + w + '" height="' + h + '" role="img" aria-label="' + plural(total[0], 'preuve envoyée', 'preuves envoyées') + ' et ' + plural(total[1], 'approuvée') + ' sur la période">' + g +
        '<path class="line s1" d="' + path('sent') + '"/><path class="line s2" d="' + path('ok') + '"/><g class="cursor" hidden><line y1="' + m.t + '" y2="' + (h - m.b) + '"/><circle class="s1" r="5"/><circle class="s2" r="5"/></g></svg><div class="tip" hidden></div>';
      const cursor = plot.querySelector('.cursor'), tip = plot.querySelector('.tip');
      const hide = () => { cursor.setAttribute('hidden', ''); cursor.style.display = 'none'; tip.hidden = true; };
      hide();
      plot.onpointermove = e => {
        const px = e.clientX - plot.getBoundingClientRect().left;
        const i = Math.max(0, Math.min(pts.length - 1, Math.round((px - m.l) / (w - m.l - m.r) * (pts.length - 1))));
        const p = pts[i], cx = x(i);
        cursor.style.display = '';
        const [line, a, b] = cursor.children;
        line.setAttribute('x1', cx); line.setAttribute('x2', cx);
        a.setAttribute('cx', cx); a.setAttribute('cy', y(p.sent));
        b.setAttribute('cx', cx); b.setAttribute('cy', y(p.ok));
        mount(tip, html`<strong>${p.full}</strong><span><i class="s1"></i>Envoyées <b>${p.sent}</b></span><span><i class="s2"></i>Approuvées <b>${p.ok}</b></span>`);
        tip.hidden = false;
        tip.style.left = Math.max(0, Math.min(w - tip.offsetWidth, cx > w / 2 ? cx - tip.offsetWidth - 14 : cx + 14)) + 'px';
      };
      plot.onpointerleave = hide;
    };
    render();
    if ('ResizeObserver' in window) {
      let last = plot.clientWidth;
      new ResizeObserver(() => { if (plot.clientWidth && plot.clientWidth !== last) { last = plot.clientWidth; render(); } }).observe(plot);
    }
  }

  /** Barres horizontales étiquetées ; rows : { label, value, note }. */
  function bars(rows) {
    const max = Math.max(1, ...rows.map(r => r.value));
    return html`<ul class="bars">${rows.map(r => html`<li><span class="bar-label">${r.label}</span><span class="bar-value">${num(r.value)}${r.note ? html` <small>${r.note}</small>` : ''}</span><span class="bar"><i style="width:${raw((r.value / max * 100).toFixed(1))}%"></i></span></li>`)}</ul>`;
  }

  window.Charts = { timeline, bars };
})();
