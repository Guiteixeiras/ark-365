import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { RAIZ } from './apoio.mjs';

const ctx = vm.createContext({});
vm.runInContext(fs.readFileSync(path.join(RAIZ, 'app/bichinho.js'), 'utf8') + ';globalThis.b=bichinho', ctx);
const B = ctx.b;
const dias = (ini, n) => Array.from({ length: n }, (_, i) => new Date(Date.parse(ini) + i * 864e5).toISOString().slice(0, 10));
const item = k => ({ n: 'x', k, p: 10 });
const bom = { r: 5, sleep: 8, w: {}, c: { m: { cafe: [item(500)], almoco: [item(700)], lanche: [], jantar: [item(600)] }, a: 8 } };
const ruim = { r: 1, c: null };
const metas = { kcal: 0, agua: 8 };
const has = e => !!e;
const roda = (seq, hora = 15) => { const d = dias('2026-11-01', seq.length), E = {}; seq.forEach((e, i) => { if (e) E[d[i]] = e; }); return B.estado({ dias: d, E, has, metas, hoje: d[d.length - 1], hora }); };

test('dia bem cuidado e dia largado', () => {
  assert.equal(B.cuidado(bom, metas, true).total, 100);
  assert.ok(B.cuidado(ruim, metas, true).total < 35);
  assert.equal(B.cuidado(undefined, metas, false).total, 0);
  assert.equal(B.cuidado(bom, { kcal: 1800, agua: 8 }, true).comida, 100, 'bateu a meta');
  assert.ok(B.cuidado(bom, { kcal: 3600, agua: 8 }, true).comida < 60, 'comeu metade da meta');
});

test('adoece depois de 2 dias ruins, e não por 1', () => {
  assert.equal(roda([bom, ruim, bom, bom]).doente, false);
  assert.equal(roda([bom, ruim, ruim, bom]).doente, true, 'hoje bom não cura sozinho');
  assert.equal(roda([bom, null, null, null]).doente, true, 'sumiu do app');
});

test('sara com 2 dias bons seguidos', () => {
  assert.equal(roda([ruim, ruim, bom, ruim, bom]).doente, true, 'bom, ruim, bom não sara');
  assert.equal(roda([ruim, ruim, bom, bom, ruim]).doente, false);
  assert.equal(roda([ruim, ruim, bom, bom]).doente, false, 'o segundo bom pode ser hoje');
});

test('evolui pelos dias bem cuidados e libera acessórios', () => {
  assert.equal(roda([bom]).estagio.nome, 'Filhote');
  const st = roda(Array(20).fill(bom));
  assert.equal(st.estagio.nome, 'Jovem');
  assert.equal(st.cuidados, 20);
  assert.equal(st.proximo.nome, 'Adulto');
  assert.deepEqual([...B.liberados(20).map(a => a.id)], ['laco', 'oculos']);
  assert.equal(roda(Array(160).fill(bom)).estagio.nome, 'Lendário');
});

test('humor: dorme de madrugada, triste à tarde sem cuidado, feliz bem cuidado', () => {
  assert.equal(roda([bom], 2).expr, 'dormindo');
  assert.equal(roda([bom, bom, { r: 1 }], 15).expr, 'triste');
  assert.equal(roda([bom], 15).expr, 'feliz');
  assert.equal(roda([bom, { c: { m: { cafe: [], almoco: [], lanche: [], jantar: [] }, a: 1 }, r: 4, sleep: 8, w: {} }], 15).menor, 'comida');
});

test('desenhos: tudo 24x24 e cada expressão, doença e acessório desenha', () => {
  for (const [k, e] of Object.entries(B.ESPECIES)) {
    assert.equal(e.grade.length, 24, k);
    for (const l of e.grade) assert.equal(l.length, 24, k + ': ' + l);
    for (const ex of ['normal', 'feliz', 'triste', 'dormindo', 'doente']) for (const a of ['', ...B.ACESSORIOS.map(x => x.id)]) {
      const s = B.desenhar(k, { expr: ex, doente: ex === 'doente', acessorio: a });
      assert.match(s, /^<svg [^>]+>(<rect [^>]+\/>)+<\/svg>$/);
      assert.ok(!/undefined|NaN/.test(s));
    }
  }
});

test('tabela TACO convertida', () => {
  const c = vm.createContext({ self: {} });
  vm.runInContext(fs.readFileSync(path.join(RAIZ, 'app/dados/alimentos.js'), 'utf8'), c);
  const t = c.self.TACO;
  assert.ok(t.itens.length > 550);
  const a = t.itens.find(x => x[1] === 'Arroz, tipo 1, cozido');
  assert.deepEqual([a[3], a[4], a[5]], [128, 2.5, 28.1]);
  for (const x of t.itens) { assert.ok(x[3] >= 0 && x[3] <= 900, x[1]); assert.ok(t.categorias[x[2]], x[1]); }
});
