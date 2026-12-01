/* Leitor de código de barras (EAN-13, EAN-8 e UPC-A) em JavaScript puro, sem biblioteca.
   Varre linhas da imagem, mede a largura de cada barra e confere o dígito verificador.
   Funciona sem internet: a câmera só entrega a imagem, a leitura é toda aqui. */
const codigoBarras = (() => {
  'use strict';
  // larguras (em módulos) de cada dígito: espaço-barra-espaço-barra no lado esquerdo (L), o contrário no direito (R)
  const L = [[3, 2, 1, 1], [2, 2, 2, 1], [2, 1, 2, 2], [1, 4, 1, 1], [1, 1, 3, 2], [1, 2, 3, 1], [1, 1, 1, 4], [1, 3, 1, 2], [1, 2, 1, 3], [3, 1, 1, 2]];
  const G = L.map(p => p.slice().reverse());
  const PARIDADE = ['LLLLLL', 'LLGLGG', 'LLGGLG', 'LLGGGL', 'LGLLGG', 'LGGLLG', 'LGGGLL', 'LGLGLG', 'LGLGGL', 'LGGLGL'];

  const confere = s => {
    const n = s.split('').map(Number), c = n.pop();
    let t = 0;
    n.reverse().forEach((x, i) => { t += x * (i % 2 ? 1 : 3); });
    return (10 - t % 10) % 10 === c;
  };

  /* Distância de borda a borda parecida: barra + espaço vizinhos somados. O borrão engorda as barras e
     emagrece os espaços na mesma medida, então a soma dos dois quase não muda. */
  const darks = (p, inicioEscuro) => inicioEscuro ? p[0] + p[2] : p[1] + p[3];
  const TAB = [];
  L.forEach((p, d) => TAB.push({ d, g: false, e1: p[0] + p[1], e2: p[1] + p[2], p }));
  G.forEach((p, d) => TAB.push({ d, g: true, e1: p[0] + p[1], e2: p[1] + p[2], p }));
  function digito(r, i, comG) {
    const s = r[i] + r[i + 1] + r[i + 2] + r[i + 3];
    const t1 = (r[i] + r[i + 1]) * 7 / s, t2 = (r[i + 1] + r[i + 2]) * 7 / s, e1 = Math.round(t1), e2 = Math.round(t2);
    if (Math.abs(t1 - e1) < .42 && Math.abs(t2 - e2) < .42) {
      // o lado direito começa com barra; o esquerdo, com espaço
      const inicioEscuro = !comG, escuro = darks([r[i], r[i + 1], r[i + 2], r[i + 3]], inicioEscuro) * 7 / s;
      const c = TAB.filter(x => x.e1 === e1 && x.e2 === e2 && (comG || !x.g));
      if (c.length) { // 1/7 e 2/8 têm as mesmas distâncias: desempata pela quantidade de escuro
        const m = c.reduce((a, x) => Math.abs(darks(x.p, inicioEscuro) - escuro) < Math.abs(darks(a.p, inicioEscuro) - escuro) ? x : a);
        return { d: m.d, g: m.g, e: 0 };
      }
    }
    return digitoLarg(r, i, comG);
  }
  function digitoLarg(r, i, comG) {
    const s = r[i] + r[i + 1] + r[i + 2] + r[i + 3], n = [r[i] * 7 / s, r[i + 1] * 7 / s, r[i + 2] * 7 / s, r[i + 3] * 7 / s];
    let m = null;
    const tenta = (tab, g) => tab.forEach((p, d) => {
      const e = Math.abs(n[0] - p[0]) + Math.abs(n[1] - p[1]) + Math.abs(n[2] - p[2]) + Math.abs(n[3] - p[3]);
      if (!m || e < m.e) m = { d, g, e };
    });
    tenta(L, false);
    if (comG) tenta(G, true);
    return m && m.e < 1.6 ? m : null;
  }
  // guarda: n faixas quase iguais a um módulo
  const guarda = (r, i, n, mod) => { for (let k = 0; k < n; k++) if (r[i + k] < mod * .4 || r[i + k] > mod * 2.2) return false; return true; };

  /** r: larguras das faixas; i: índice da primeira barra da guarda inicial */
  function tentar(r, i) {
    const mod = (r[i] + r[i + 1] + r[i + 2]) / 3;
    if (i < 1 || r[i - 1] < mod * 4 || !guarda(r, i, 3, mod)) return null; // precisa de margem branca antes
    // EAN-13 e UPC-A: 3 + 24 + 5 + 24 + 3 faixas
    if (i + 59 <= r.length && guarda(r, i + 27, 5, mod) && guarda(r, i + 56, 3, mod)) {
      let esq = '', par = '', dir = '', ok = true;
      for (let k = 0; k < 6 && ok; k++) { const x = digito(r, i + 3 + 4 * k, true); if (!x) ok = false; else { esq += x.d; par += x.g ? 'G' : 'L'; } }
      for (let k = 0; k < 6 && ok; k++) { const x = digito(r, i + 32 + 4 * k, false); if (!x) ok = false; else dir += x.d; }
      const p = PARIDADE.indexOf(par);
      if (ok && p >= 0 && confere(p + esq + dir)) return p + esq + dir;
    }
    // EAN-8: 3 + 16 + 5 + 16 + 3
    if (i + 43 <= r.length && guarda(r, i + 19, 5, mod) && guarda(r, i + 40, 3, mod)) {
      let s = '', ok = true;
      for (let k = 0; k < 4 && ok; k++) { const x = digito(r, i + 3 + 4 * k, false); if (!x) ok = false; else s += x.d; }
      for (let k = 0; k < 4 && ok; k++) { const x = digito(r, i + 24 + 4 * k, false); if (!x) ok = false; else s += x.d; }
      if (ok && confere(s)) return s;
    }
    return null;
  }

  function procurar(larg, escuraPrimeiro) {
    for (const sentido of [1, -1]) {
      const faixas = sentido > 0 ? larg : larg.slice().reverse();
      const corDa = i => { const j = sentido > 0 ? i : larg.length - 1 - i; return (j % 2 === 0) === escuraPrimeiro ? 1 : 0; };
      for (let i = 1; i < faixas.length - 40; i++) if (corDa(i) === 1) { const c = tentar(faixas, i); if (c) return c; }
    }
    return null;
  }

  /* Jeito 1, pra foto borrada: acha os picos de claro e de escuro (com folga pra ignorar ruído),
     e põe cada borda no meio-termo entre um pico e o seguinte. Barra fina borrada continua aparecendo. */
  function porPicos(v) {
    const n = v.length;
    let lo = 255, hi = 0;
    for (let k = 0; k < n; k++) { if (v[k] < lo) lo = v[k]; if (v[k] > hi) hi = v[k]; }
    if (hi - lo < 40) return null;
    // a folga acompanha o contraste de perto: num canto com sombra, as barras finas têm pouco contraste
    const w = Math.max(8, Math.floor(n / 24)), amp = new Float64Array(n), ext = [];
    for (let k = 0; k < n; k++) {
      let a = 255, b = 0;
      for (let j = Math.max(0, k - w), f = Math.min(n, k + w + 1); j < f; j++) { if (v[j] < a) a = v[j]; if (v[j] > b) b = v[j]; }
      amp[k] = Math.max(18, (b - a) * .2);
    }
    let modo = 0, iMax = 0, iMin = 0;
    for (let k = 1; k < n; k++) {
      if (modo >= 0 && v[k] > v[iMax]) iMax = k;
      if (modo <= 0 && v[k] < v[iMin]) iMin = k;
      if (modo >= 0 && v[iMax] - v[k] >= amp[k]) { ext.push([iMax, 0]); modo = -1; iMin = k; }
      else if (modo <= 0 && v[k] - v[iMin] >= amp[k]) { ext.push([iMin, 1]); modo = 1; iMax = k; }
    }
    ext.push(modo === 1 ? [iMax, 0] : [iMin, 1]);
    if (ext.length < 42) return null;
    const bordas = [];
    for (let i = 1; i < ext.length; i++) {
      // a borda é o centro da subida (ou descida) de luz entre um pico e o seguinte: com borrão, é ali que ela fica
      const a = ext[i - 1][0], b = ext[i][0];
      let s = 0, sx = 0;
      for (let k = a; k < b; k++) { const d = Math.abs(v[k + 1] - v[k]); s += d; sx += d * (k + .5); }
      bordas.push(s ? sx / s : (a + b) / 2);
    }
    const pos = [0, ...bordas, n], larg = [];
    for (let k = 1; k < pos.length; k++) larg.push(Math.max(.1, pos[k] - pos[k - 1]));
    return procurar(larg, ext[0][1] === 1);
  }

  /** v: tons de cinza de uma linha (0 escuro, 255 claro). Devolve o código ou null. */
  function linha(v) {
    return porPicos(v) || porLimiar(v);
  }

  /* Jeito 2, pra luz desigual: limiar que acompanha a luz e borda com fração de pixel. */
  function porLimiar(v) {
    const n = v.length;
    if (n < 60) return null;
    // limiar que acompanha a luz: meio-termo entre o mais escuro e o mais claro de uma janela em volta
    const w = Math.max(8, Math.floor(n / 24)), lim = new Float64Array(n), escuro = new Uint8Array(n);
    for (let k = 0; k < n; k++) {
      let lo = 255, hi = 0;
      for (let j = Math.max(0, k - w), b = Math.min(n, k + w + 1); j < b; j++) { if (v[j] < lo) lo = v[j]; if (v[j] > hi) hi = v[j]; }
      lim[k] = (lo + hi) / 2;
      escuro[k] = hi - lo >= 30 && v[k] < lim[k] ? 1 : 0; // sem contraste em volta: é fundo claro
    }
    // a borda de cada barra fica onde a luz cruza o meio-termo, com fração de pixel: aguenta foto borrada
    const bordas = [];
    for (let k = 1; k < n; k++) if (escuro[k] !== escuro[k - 1]) {
      const t = (lim[k] + lim[k - 1]) / 2, d = v[k] - v[k - 1];
      bordas.push(k - 1 + (d ? Math.max(0, Math.min(1, (t - v[k - 1]) / d)) : .5));
    }
    if (bordas.length < 40) return null;
    const pos = [0, ...bordas, n], larg = [];
    for (let k = 1; k < pos.length; k++) larg.push(pos[k] - pos[k - 1]);
    return procurar(larg, escuro[0] === 1);
  }

  /** Lê uma imagem {data RGBA, width, height}. Varre várias linhas (e colunas, pro código em pé).
      Só devolve um código achado em pelo menos duas linhas diferentes. */
  function ler(img) {
    const { data, width: W, height: H } = img, achados = {};
    const cinza = (x, y) => { const k = (y * W + x) * 4; return (data[k] * 77 + data[k + 1] * 150 + data[k + 2] * 29) >> 8; };
    const vota = c => { if (c) { achados[c] = (achados[c] || 0) + 1; if (achados[c] >= 2) return c; } return null; };
    for (const f of [.5, .44, .56, .38, .62, .32, .68, .26, .74, .2, .8]) {
      const y = Math.floor(H * f), v = new Uint8Array(W);
      for (let x = 0; x < W; x++) v[x] = cinza(x, y);
      const c = vota(linha(v));
      if (c) return c;
    }
    for (const f of [.5, .42, .58, .34, .66]) {
      const x = Math.floor(W * f), v = new Uint8Array(H);
      for (let y = 0; y < H; y++) v[y] = cinza(x, y);
      const c = vota(linha(v));
      if (c) return c;
    }
    return null;
  }

  return { ler, linha, confere };
})();
if (typeof module === 'object') module.exports = codigoBarras;
