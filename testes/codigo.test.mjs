// O leitor de código de barras contra códigos desenhados aqui: tortos de luz, borrados, com ruído, de cabeça pra baixo e em pé.
import test from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import path from 'node:path';
import { RAIZ } from './apoio.mjs';

const leitor = createRequire(import.meta.url)(path.join(RAIZ, 'app/codigo.js'));
const L = ['0001101', '0011001', '0010011', '0111101', '0100011', '0110001', '0101111', '0111011', '0110111', '0001011'];
const R = L.map(p => [...p].map(c => c === '0' ? '1' : '0').join(''));
const G = R.map(p => [...p].reverse().join(''));
const PAR = ['LLLLLL', 'LLGLGG', 'LLGGLG', 'LLGGGL', 'LGLLGG', 'LGGLLG', 'LGGGLL', 'LGLGLG', 'LGLGGL', 'LGGLGL'];
const modulos = c => c.length === 13
  ? '101' + [...c.slice(1, 7)].map((d, i) => (PAR[c[0]][i] === 'L' ? L : G)[d]).join('') + '01010' + [...c.slice(7)].map(d => R[d]).join('') + '101'
  : '101' + [...c.slice(0, 4)].map(d => L[d]).join('') + '01010' + [...c.slice(4)].map(d => R[d]).join('') + '101';

// uma linha de pixels: margem branca, barras com largura quebrada, borrão, luz desigual e ruído
function linha(c, { mod = 2.7, borrao = 1, ruido = 12, luz = 60, margem = 30, inverte = false } = {}) {
  let m = modulos(c);
  if (inverte) m = [...m].reverse().join('');
  const largura = Math.ceil(margem * 2 + m.length * mod), v = new Float64Array(largura);
  for (let x = 0; x < largura; x++) { const k = Math.floor((x - margem) / mod); v[x] = k >= 0 && k < m.length && m[k] === '1' ? 30 : 225; }
  const b = new Float64Array(largura);
  for (let x = 0; x < largura; x++) { let s = 0, n = 0; for (let d = -borrao; d <= borrao; d++) if (v[x + d] != null) { s += v[x + d]; n++; } b[x] = s / n; }
  let semente = 7;
  const sorte = () => (semente = semente * 16807 % 2147483647) / 2147483647;
  return Uint8Array.from(b, (x, i) => Math.max(0, Math.min(255, x - luz * i / largura + (sorte() - .5) * ruido)));
}
function imagem(c, emPe = false) {
  const l = linha(c, { mod: 3.1 }), W = emPe ? 120 : l.length, H = emPe ? l.length : 120, data = new Uint8ClampedArray(W * H * 4).fill(255);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const g = l[emPe ? y : x], k = (y * W + x) * 4; data[k] = data[k + 1] = data[k + 2] = g; }
  return { data, width: W, height: H };
}

const CODIGOS = ['7891000100103', '7894900011517', '0012345678905', '9780306406157', '7896004000015'];

test('dígito verificador', () => {
  for (const c of CODIGOS) assert.ok(leitor.confere(c), c);
  assert.ok(leitor.confere('96385074'));
  assert.ok(!leitor.confere('7891000100104'));
});

// Limite: barra com pelo menos 2 pixels e borrão de até uma barra. Abaixo disso, é aproximar o celular.
test('lê EAN-13 e EAN-8 em várias larguras de barra', () => {
  for (const c of [...CODIGOS, '96385074', '40170725'])
    for (const mod of [2, 2.3, 2.7, 3.4, 5]) assert.equal(leitor.linha(linha(c, { mod, borrao: mod < 2.5 ? 0 : 1 })), c, c + ' mod ' + mod);
});

test('aguenta borrão, ruído, luz torta e código de cabeça pra baixo', () => {
  for (const c of CODIGOS) {
    assert.equal(leitor.linha(linha(c, { borrao: 2, mod: 4.2 })), c, 'borrão ' + c);
    assert.equal(leitor.linha(linha(c, { ruido: 40 })), c, 'ruído ' + c);
    assert.equal(leitor.linha(linha(c, { luz: 120 })), c, 'luz ' + c);
    assert.equal(leitor.linha(linha(c, { inverte: true })), c, 'invertido ' + c);
  }
});

test('não inventa código', () => {
  let semente = 3;
  const sorte = () => (semente = semente * 48271 % 2147483647) / 2147483647;
  for (let k = 0; k < 300; k++) {
    const v = Uint8Array.from({ length: 400 }, () => (sorte() < .5 ? 30 : 220));
    assert.equal(leitor.linha(v), null);
  }
  assert.equal(leitor.linha(new Uint8Array(400).fill(200)), null);
  const meio = linha('7891000100103', { mod: 3 }), cortado = meio.slice(0, Math.floor(meio.length * .6));
  assert.equal(leitor.linha(cortado), null, 'código cortado');
});

test('lê a imagem inteira, deitada ou em pé', () => {
  assert.equal(leitor.ler(imagem('7891000100103')), '7891000100103');
  assert.equal(leitor.ler(imagem('96385074', true)), '96385074');
});
