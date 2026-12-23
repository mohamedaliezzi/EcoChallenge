// Courbes de niveau : la signature visuelle d'EcoChallenge, commune à l'application Android et au web.
// Un relief est calculé à partir d'un texte (titre du défi, page…) : le même texte donne toujours le même relief.
(function () {
  function random(seed) {
    let h = 2166136261;
    for (const c of String(seed)) h = Math.imul(h ^ c.charCodeAt(0), 16777619);
    return function () {
      h += 0x6D2B79F5;
      let t = Math.imul(h ^ (h >>> 15), 1 | h);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  /** Hauteur du terrain : quelques collines et une légère ondulation. */
  function terrain(seed, ratio, focus) {
    const r = random(seed);
    const hills = [];
    const count = focus ? 3 : 4;
    for (let i = 0; i < count; i++) {
      hills.push({ x: r() * ratio, y: r(), s: .22 + r() * .3, a: .45 + r() * .5 });
    }
    if (focus) hills.push({ x: focus[0] * ratio, y: focus[1], s: .42, a: 1.7 });
    const p = [r() * 6, r() * 6, 2 + r() * 2, 2 + r() * 2];
    return function (x, y) {
      let z = .08 * Math.sin(x * p[2] + p[0]) + .08 * Math.cos(y * p[3] + p[1]);
      for (const h of hills) {
        const dx = x - h.x, dy = y - h.y;
        z += h.a * Math.exp(-(dx * dx + dy * dy) / (2 * h.s * h.s));
      }
      return z;
    };
  }

  function draw(canvas) {
    const w = canvas.clientWidth, h = canvas.clientHeight;
    if (!w || !h) return;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.round(w * dpr);
    canvas.height = Math.round(h * dpr);
    const ctx = canvas.getContext('2d');
    ctx.scale(dpr, dpr);
    const focus = canvas.dataset.focus ? canvas.dataset.focus.split(',').map(Number) : null;
    const z = terrain(canvas.dataset.contours, w / h, focus);
    const step = Math.max(5, Math.min(9, w / 110));
    const cols = Math.ceil(w / step), rows = Math.ceil(h / step);
    const grid = [];
    for (let j = 0; j <= rows; j++) {
      const row = new Float32Array(cols + 1);
      for (let i = 0; i <= cols; i++) row[i] = z(i * step / h, j * step / h);
      grid.push(row);
    }
    const color = getComputedStyle(canvas).getPropertyValue('--hero-line').trim() || '182, 240, 210';
    const strength = Number(canvas.dataset.strength || 1);
    const gap = Number(canvas.dataset.gap || .085);
    let n = 0;
    for (let level = -.2; level < 3; level += gap, n++) {
      const major = n % 5 === 0;
      ctx.beginPath();
      for (let j = 0; j < rows; j++) {
        for (let i = 0; i < cols; i++) segment(ctx, grid, i, j, level, step);
      }
      ctx.strokeStyle = 'rgba(' + color + ',' + ((major ? .42 : .2) * strength) + ')';
      ctx.lineWidth = major ? 1.3 : 1;
      ctx.stroke();
    }
  }

  /** Un pas de l'algorithme des « marching squares ». */
  function segment(ctx, g, i, j, v, s) {
    const a = g[j][i], b = g[j][i + 1], c = g[j + 1][i + 1], d = g[j + 1][i];
    const code = (a > v ? 8 : 0) | (b > v ? 4 : 0) | (c > v ? 2 : 0) | (d > v ? 1 : 0);
    if (code === 0 || code === 15) return;
    const top = [(i + (v - a) / (b - a)) * s, j * s];
    const right = [(i + 1) * s, (j + (v - b) / (c - b)) * s];
    const bottom = [(i + (v - d) / (c - d)) * s, (j + 1) * s];
    const left = [i * s, (j + (v - a) / (d - a)) * s];
    const line = (p, q) => { ctx.moveTo(p[0], p[1]); ctx.lineTo(q[0], q[1]); };
    switch (code) {
      case 1: case 14: line(left, bottom); break;
      case 2: case 13: line(bottom, right); break;
      case 3: case 12: line(left, right); break;
      case 4: case 11: line(top, right); break;
      case 6: case 9: line(top, bottom); break;
      case 7: case 8: line(left, top); break;
      case 5: line(left, top); line(bottom, right); break;
      case 10: line(left, bottom); line(top, right); break;
    }
  }

  const observer = 'ResizeObserver' in window
    ? new ResizeObserver(entries => entries.forEach(e => draw(e.target))) : null;

  /** Dessine tous les reliefs présents dans l'élément donné. */
  window.drawContours = function (root) {
    (root || document).querySelectorAll('canvas[data-contours]').forEach(c => {
      if (c.dataset.ready) return;
      c.dataset.ready = '1';
      if (observer) observer.observe(c); else draw(c);
    });
  };
})();
