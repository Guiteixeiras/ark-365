/* Bichinho: desenhos (pixel art original, 24x24) e regras de humor, doença e evolução.
   Tudo é calculado a partir dos registros dos dias: nada aqui é guardado à parte. */
const bichinho = (() => {
  'use strict';

  /* ---------- desenhos ---------- */
  // cada letra é uma cor da paleta da espécie; "." é transparente
  const ESPECIES = {
    espirito: {
      nome: 'Espiritozinho', desc: 'Um fantasminha de máscara, quietinho e curioso.',
      cores: { o: '#2b1d4a', b: '#cdbcff', B: '#a58cf2', h: '#f4efff', w: '#fffdf8', g: '#ded6ee', e: '#1a1226', p: '#ffb3c7', m: '#8a6a9a' },
      doente: { b: '#c4d6b0', B: '#9db58a', h: '#eef5e4' },
      grade: [
        '........................',
        '........................',
        '........oooooooo........',
        '......oobbbbbbbboo......',
        '.....obbbbbbbbbbbbo.....',
        '....obbbhhbbbbbbbbbo....',
        '...obbbhbbbbbbbbbbbbo...',
        '...obbbwwwwwwwwwwbbbo...',
        '..obbwwwwwwwwwwwwwwbbo..',
        '..obwwwwwwwwwwwwwwwwbo..',
        '..obwwwwwwwwwwwwwwwwbo..',
        '..obwwwwwwwwwwwwwwwwbo..',
        '..obwwwwwwwwwwwwwwwwbo..',
        '..obgwwwwwwwwwwwwwwgbo..',
        '..obbgwwwwwwwwwwwwgbbo..',
        '..obbbggwwwwwwwwggbbbo..',
        '..obbbbbggggggggbbbbbo..',
        '..oBbbbbbbbbbbbbbbbbBo..',
        '..oBBbbbbbbbbbbbbbbBBo..',
        '..oBBBbbbbbbbbbbbbBBBo..',
        '..oBBBBbbBBbbBBbbBBBBo..',
        '...oBBoBBBBooBBBBoBBo...',
        '....oo.oooo..oooo.oo....',
        '........................',
      ],
      olhos: [[7, 10], [15, 10]], boca: [11, 13], bochechas: [[5, 13], [18, 13]], topo: 2, pescoco: 16, flutua: true, mascara: true,
    },
    foca: {
      nome: 'Foca', desc: 'Uma foquinha redonda que adora um peixinho.',
      cores: { o: '#273241', s: '#b7c6d8', S: '#8ea2b9', h: '#e9f0f8', w: '#eef3f8', e: '#10141b', n: '#3b2b2b', k: '#5c6b7d', p: '#ffb3c7', m: '#3b2b2b', f: '#7a8da4' },
      doente: { s: '#bfcfae', S: '#97ab88', w: '#eef4e3', f: '#8a9e7c' },
      grade: [
        '........................',
        '........................',
        '........................',
        '........oooooooo........',
        '......oossssssssoo......',
        '.....osssssssssssso.....',
        '....osshhsssssssssso....',
        '...osshsssssssssssssso..',
        '...osssssssssssssssso...',
        '..osssssssssssssssssso..',
        '..osssssssssssssssssso..',
        '..osssssssssssssssssso..',
        '..osssssswwwwwwwsssssso.',
        '..ossssswwwwwwwwwsssso..',
        '..oSsssswwwwwwwwwssssSo.',
        '.ofSssswwwwwwwwwwwsssSfo',
        'offSsswwwwwwwwwwwwssSffo',
        '.ooSSswwwwwwwwwwwwsSSoo.',
        '..oSSSswwwwwwwwwwwsSSSo.',
        '..oSSSSswwwwwwwwwsSSSSo.',
        '...oSSSSSwwwwwwwSSSSSo..',
        '....ooSSSSSSSSSSSSSoo...',
        '...offoooooooooooooffo..',
        '...ooo............ooo...',
      ],
      olhos: [[7, 9], [15, 9]], boca: [11, 12], bochechas: [[5, 12], [18, 12]], bigode: true, topo: 3, pescoco: 15,
    },
  };

  // expressões: olho 2 de largura x 3 de altura
  const OLHOS = {
    normal: ['eh', 'ee', 'ee'],
    feliz: ['..', 'ee', 'e.'],
    triste: ['..', 'ee', 'ee'],
    dormindo: ['..', '..', 'ee'],
    doente: ['e.', '.e', 'e.'],
  };
  const BOCA = { normal: ['mm'], feliz: ['m..m', '.mm.'], triste: ['.mm.', 'm..m'], dormindo: ['mm'], doente: ['m.m.'] };

  // acessórios: grades pequenas, ancoradas no topo, nos olhos ou no pescoço
  const ACESSORIOS = [
    { id: 'laco', nome: 'Laço', dias: 5, ancora: 'topo', dx: 13, dy: -1, cores: { r: '#ff6a1a', R: '#c94e0e' }, g: ['rr.rr', 'rRRRr', 'rr.rr'] },
    { id: 'oculos', nome: 'Óculos escuros', dias: 15, ancora: 'olhos', dx: 5, dy: 0, cores: { k: '#16131f', l: '#3a3550' }, g: ['kkkkkkkkkkkkkk', 'kllkkkkkkkkllk', '.kkk......kkk.'] },
    { id: 'gorro', nome: 'Gorro', dias: 30, ancora: 'topo', dx: 5, dy: -4, cores: { a: '#6324d6', A: '#4a1aa3', c: '#fff' }, g: ['......cc......', '.....aaaa.....', '...aaaaaaaa...', '..aaAaaAaaAa..', '.aaAaaAaaAaaa.', 'cccccccccccccc'] },
    { id: 'cachecol', nome: 'Cachecol', dias: 60, ancora: 'pescoco', dx: 4, dy: 0, cores: { r: '#ff6a1a', y: '#ffb25c' }, g: ['rryyrryyrryyrryy', '.....ryry.......', '.....yryr.......'] },
    { id: 'coroa', nome: 'Coroa', dias: 100, ancora: 'topo', dx: 8, dy: -3, cores: { y: '#ffcf33', Y: '#d9a400', r: '#ff6a1a' }, g: ['y..y..y.', 'yy.yy.yy', 'yyyryyyy', 'YYYYYYYY'] },
  ];
  const ESTAGIOS = [['Filhote', 0, .78], ['Jovem', 15, .9], ['Adulto', 60, 1], ['Lendário', 150, 1]];

  function desenhar(id, o = {}) {
    const E = ESPECIES[id] || ESPECIES.espirito, cor = { ...E.cores, ...(o.doente ? E.doente : {}) };
    const px = E.grade.map(l => l.split('').concat(Array(24).fill('.')).slice(0, 24));
    const pinta = (x, y, c) => { if (x >= 0 && x < 24 && y >= 0 && y < 24 && c !== '.') px[y][x] = c; };
    const ex = o.expr || 'normal';
    E.olhos.forEach(([x, y]) => OLHOS[ex].forEach((l, j) => [...l].forEach((c, i) => pinta(x + i, y + j, c === '.' ? (px[y + j][x + i] === 'e' ? 'w' : '.') : c))));
    const b = BOCA[ex]; b.forEach((l, j) => [...l].forEach((c, i) => pinta(E.boca[0] + 1 - Math.floor(l.length / 2) + i, E.boca[1] + j, c)));
    if (ex === 'feliz' || ex === 'normal') E.bochechas.forEach(([x, y]) => { pinta(x, y, 'p'); pinta(x + 1, y, 'p'); });
    // a borda da máscara: onde o branco encosta no corpo
    if (E.mascara) { const k = px.map(l => l.slice()); for (let y = 1; y < 23; y++) for (let x = 1; x < 23; x++) if (k[y][x] === 'w' && [k[y - 1][x], k[y + 1][x], k[y][x - 1], k[y][x + 1]].some(c => 'bBh'.includes(c))) px[y][x] = 'g'; }
    if (E.bigode) for (const [x, y] of [[6, 13], [5, 14], [17, 13], [18, 14]]) pinta(x, y, 'k');
    if (E.bigode) { pinta(11, 11, 'n'); pinta(12, 11, 'n'); }
    let r = '';
    for (let y = 0; y < 24; y++) for (let x = 0; x < 24; x++) { const c = px[y][x]; if (c !== '.' && cor[c]) r += `<rect x="${x}" y="${y}" width="1" height="1" fill="${cor[c]}"/>`; }
    const a = ACESSORIOS.find(x => x.id === o.acessorio);
    if (a) {
      const y0 = a.ancora === 'topo' ? E.topo + a.dy : a.ancora === 'olhos' ? E.olhos[0][1] + a.dy : E.pescoco + a.dy;
      a.g.forEach((l, j) => [...l].forEach((c, i) => { if (c !== '.' && a.cores[c]) r += `<rect x="${a.dx + i}" y="${y0 + j}" width="1" height="1" fill="${a.cores[c]}"/>`; }));
    }
    return `<svg viewBox="-2 -4 28 28" shape-rendering="crispEdges" aria-hidden="true">${r}</svg>`;
  }

  /* ---------- regras ---------- */
  const REF = ['cafe', 'almoco', 'lanche', 'jantar'];
  const kcalDo = e => { let k = 0, p = 0, n = 0; const c = e && e.c; if (c && c.m) for (const r of REF) for (const x of c.m[r] || []) { k += x.k || 0; p += x.p || 0; n++; } return { k: Math.round(k), p: Math.round(p), itens: n }; };
  const refeicoes = e => { const c = e && e.c; return c && c.m ? REF.filter(r => (c.m[r] || []).length).length : 0; };

  /** Cuidado de um dia, de 0 a 100 em cada parte. metas: {kcal, agua} */
  function cuidado(e, metas, temRegistro) {
    if (!e) return { comida: 0, agua: 0, energia: 0, alegria: 0, total: 0 };
    const nr = refeicoes(e), { k } = kcalDo(e);
    let comida = [0, 45, 75, 100, 100][nr];
    if (metas.kcal && k) { const d = Math.abs(1 - k / metas.kcal); comida = Math.round(comida * .5 + Math.max(0, 100 - d * 200) * .5); }
    const agua = Math.min(100, Math.round(((e.c && e.c.a) || 0) / (metas.agua || 8) * 100));
    const sono = e.sleep == null ? 0 : e.sleep >= 7 ? 60 : e.sleep >= 6 ? 40 : 15;
    const energia = Math.min(100, sono + (e.w || (e.h && Object.values(e.h).some(Boolean)) ? 40 : 0));
    const alegria = temRegistro ? Math.min(100, (e.r ? 40 + e.r * 12 : 55) + (e.star ? 10 : 0)) : 0;
    return { comida, agua, energia, alegria, total: Math.round((comida + agua + energia + alegria) / 4) };
  }

  /** Percorre o desafio dia a dia: doença, recuperação, dias bem cuidados. dias(d) -> [d ordenados do início até hoje] */
  function estado({ dias, E, has, metas, hoje, hora }) {
    let doente = false, ruins = 0, bons = 0, cuidados = 0, desde = '';
    const hist = [];
    for (const d of dias) {
      const c = cuidado(E[d], metas, has(E[d]));
      hist.push([d, c.total]);
      if (d === hoje) { if (doente && c.total >= 60 && bons >= 1) { doente = false; } break; }
      if (c.total >= 60) cuidados++;
      if (doente) { bons = c.total >= 60 ? bons + 1 : 0; if (bons >= 2) { doente = false; bons = 0; } }
      else { ruins = c.total < 35 ? ruins + 1 : 0; if (ruins >= 2) { doente = true; desde = d; ruins = 0; bons = 0; } }
    }
    const agora = cuidado(E[hoje], metas, has(E[hoje]));
    if (agora.total >= 60) cuidados++;
    const estagio = ESTAGIOS.filter(s => cuidados >= s[1]).pop();
    const prox = ESTAGIOS.find(s => s[1] > cuidados);
    const dormindo = hora >= 23 || hora < 6;
    const menor = ['comida', 'agua', 'energia', 'alegria'].reduce((a, k) => agora[k] < agora[a] ? k : a, 'comida');
    const expr = doente ? 'doente' : dormindo ? 'dormindo' : agora.total >= 70 ? 'feliz' : agora.total < 30 && hora >= 12 ? 'triste' : 'normal';
    return { doente, desde, faltaCurar: doente ? 2 - bons : 0, cuidados, estagio: { nome: estagio[0], escala: estagio[2] }, proximo: prox ? { nome: prox[0], falta: prox[1] - cuidados } : null, agora, menor, expr, dormindo, hist };
  }

  const FRASES = {
    doente: n => n + ' está doente. Dois dias bem cuidados seguidos e ele sara.',
    dormindo: n => n + ' está dormindo.',
    comida: n => n + ' está com fome. Registra uma refeição.',
    agua: n => n + ' está com sede. Bebe um copo d\'água.',
    energia: n => n + ' está sem energia. Um treino ou uma boa noite de sono resolvem.',
    alegria: n => n + ' quer saber como foi seu dia.',
    feliz: n => n + ' está feliz e bem cuidado.',
  };
  const frase = (st, nome) => st.doente ? FRASES.doente(nome) : st.dormindo ? FRASES.dormindo(nome) : st.agora.total >= 70 ? FRASES.feliz(nome) : FRASES[st.menor](nome);
  const liberados = cuidados => ACESSORIOS.filter(a => cuidados >= a.dias);

  return { ESPECIES, ACESSORIOS, ESTAGIOS, REF, desenhar, cuidado, estado, frase, liberados, kcalDo, refeicoes };
})();
