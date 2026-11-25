import test from 'node:test';
import assert from 'node:assert/strict';
import { ambiente, chamar, celular, dias } from './apoio.mjs';

const HOJE = '2026-11-25';
const pessoa = (n, seq, reg, u = HOJE, tr = 2) => ({ n, dia: reg + 1, seq, reg, u, tr });
const G = 'a'.repeat(32), M = 'b'.repeat(32), SENHA = 'S'.repeat(43), B = 'A'.repeat(440);

test('cinco pessoas entram, se veem e o placar sai na ordem certa', async () => {
  const env = ambiente(), p = [0, 1, 2, 3, 4].map(() => celular(env));
  const g0 = p[0].novo('placar.exemplo.workers.dev');
  await p[0].enviar(g0, pessoa('Ana', 5, 5));
  const c = p[0].lerConvite('Entra aí: ' + p[0].convite(g0));
  assert.ok(c);
  const gs = [g0];
  const outros = [pessoa('Bia', 9, 9), pessoa('Caio', 30, 30, '2026-11-20'), pessoa('Duda', 9, 12, '2026-11-24'), pessoa('Edu', 0, 0, '', null)];
  for (let i = 1; i < 5; i++) { gs[i] = p[i].novo(c.b, c.s); await p[i].enviar(gs[i], outros[i - 1]); }
  for (let i = 0; i < 5; i++) {
    const l = p[i].ordenar(await p[i].ver(gs[i]), dias, HOJE);
    assert.deepEqual([...l.map(x => x.n)], ['Duda', 'Bia', 'Ana', 'Caio', 'Edu']);
    assert.equal(l.filter(x => x.eu).length, 1);
    assert.equal(l.find(x => x.eu).n, ['Ana', 'Bia', 'Caio', 'Duda', 'Edu'][i]);
    assert.equal(l.find(x => x.n === 'Caio').viva, 0, 'parou há 5 dias: perdeu a sequência');
    assert.equal(l.find(x => x.n === 'Duda').hoje, false);
    assert.equal(l.find(x => x.n === 'Edu').tr, null);
  }
  await p[0].enviar(g0, pessoa('Ana', 99, 99));
  assert.equal(p[1].ordenar(await p[1].ver(gs[1]), dias, HOJE)[0].n, 'Ana');
  await p[0].sair(g0);
  assert.equal((await p[1].ver(gs[1])).length, 4);
});

test('o servidor não recebe nada legível, e todo pacote tem o mesmo tamanho', async () => {
  const env = ambiente(), visto = [], a = celular(env, x => visto.push(x)), g = a.novo('placar.exemplo.workers.dev');
  await a.enviar(g, pessoa('Nome Bem Marcante', 123, 234));
  await a.enviar(g, pessoa('X', 0, 0, '', null));
  const tudo = JSON.stringify(visto) + JSON.stringify(env.BD.cru.prepare('SELECT * FROM linhas').all());
  for (const s of ['Marcante', HOJE, g.s]) assert.ok(!tudo.includes(s), 'vazou ' + s);
  const n = visto.map(v => v.corpo.length);
  assert.equal(n[0], n[1]);
  assert.ok(n[0] <= 1400, 'cabe no limite da porta nativa');
  assert.ok(!tudo.includes('"h":"' + g.k), 'senha não fica guardada');
});

test('convite errado ou de outro grupo não abre nada', async () => {
  const env = ambiente(), a = celular(env), b = celular(env), g = a.novo('x.workers.dev'), h = b.novo('x.workers.dev');
  await a.enviar(g, pessoa('Ana', 1, 1));
  assert.equal((await b.ver(h)).length, 0);
  for (const t of ['', 'ark1.', 'ark1.curto.x.dev', a.convite(g).slice(0, 25), 'ark1.' + g.s + '.localhost', 'http://x']) assert.equal(a.lerConvite(t), null, t);
  for (const t of ['localhost', '10.0.0.1', '10.0.0.1:80', 'user@x.dev', 'x..dev', '-x.dev', '']) assert.equal(a.sitioDe(t), null, t);
  assert.equal(a.sitioDe('HTTPS://Placar.Nome.workers.dev/abc'), 'placar.nome.workers.dev');
});

test('pacote adulterado ou trocado de dono é ignorado', async () => {
  const env = ambiente(), a = celular(env), b = celular(env), g = a.novo('x.workers.dev'), h = b.novo(g.b, g.s);
  await a.enviar(g, pessoa('Ana', 1, 1)); await b.enviar(h, pessoa('Bia', 2, 2));
  const db = env.BD.cru, l = db.prepare('SELECT m, b FROM linhas').all();
  db.prepare('UPDATE linhas SET b = ? WHERE m = ?').run(l.find(x => x.m === g.m).b, h.m); // servidor malicioso põe o pacote da Ana na Bia
  assert.deepEqual([...(await a.ver(g)).map(x => x.n)], ['Ana']);
  db.prepare('UPDATE linhas SET b = ? WHERE m = ?').run(B, g.m);
  assert.equal((await a.ver(g)).length, 0);
});

test('números absurdos e nomes maliciosos são contidos', async () => {
  const env = ambiente(), a = celular(env), g = a.novo('x.workers.dev');
  await a.enviar(g, { n: '<img src=x>‮\u0000aaaaaaaaaaaaaaaaaaaaaaaaaaa', dia: 1e9, seq: -5, reg: 'x', u: '"><script>', tr: 999 });
  const [x] = await a.ver(g);
  assert.ok([...x.n].length <= 20 && !/[\u0000‮]/.test(x.n));
  assert.deepEqual([x.dia, x.seq, x.reg, x.u, x.tr], [0, 0, 0, '', 0]);
});

test('só o dono mexe na própria linha', async () => {
  const env = ambiente();
  assert.equal((await chamar(env, 'PUT', `/v1/g/${G}/m/${M}`, { senha: SENHA, corpo: { b: B } })).status, 200);
  assert.equal((await chamar(env, 'PUT', `/v1/g/${G}/m/${M}`, { senha: 'T'.repeat(43), corpo: { b: B } })).status, 403);
  assert.equal((await chamar(env, 'DELETE', `/v1/g/${G}/m/${M}`, { senha: 'T'.repeat(43) })).status, 403);
  assert.equal((await chamar(env, 'PUT', `/v1/g/${G}/m/${M}`, { corpo: { b: B } })).status, 401);
  assert.equal((await chamar(env, 'DELETE', `/v1/g/${G}/m/${M}`, { senha: SENHA })).status, 200);
});

test('limites: membros, grupos, tamanho, rotas e métodos', async () => {
  const env = ambiente(), id = (p, i) => (p + i).padEnd(32, '0');
  for (let i = 0; i < 12; i++) assert.equal((await chamar(env, 'PUT', `/v1/g/${G}/m/${id('c', i.toString(16))}`, { senha: SENHA, corpo: { b: B } })).status, 200);
  assert.equal((await chamar(env, 'PUT', `/v1/g/${G}/m/${M}`, { senha: SENHA, corpo: { b: B } })).status, 409);
  for (let i = 1; i < 3; i++) assert.equal((await chamar(env, 'PUT', `/v1/g/${id('d', i)}/m/${M}`, { senha: SENHA, corpo: { b: B } })).status, 200);
  assert.equal((await chamar(env, 'PUT', `/v1/g/${id('d', 9)}/m/${M}`, { senha: SENHA, corpo: { b: B } })).status, 409);
  const p = `/v1/g/${id('d', 1)}/m/${M}`;
  assert.equal((await chamar(env, 'PUT', p, { senha: SENHA, corpo: { b: 'A'.repeat(1300) } })).status, 413);
  for (const c of ['lixo', '{}', { b: 5 }, { b: 'curto' }, { b: '<'.repeat(100) }]) assert.equal((await chamar(env, 'PUT', p, { senha: SENHA, corpo: c })).status, 400);
  for (const r of ['/', '/v1/g/x', `/v1/g/${G}/m/`, `/v1/g/${G.toUpperCase()}`, `/v1/g/${G}/m/${M}/x`]) assert.equal((await chamar(env, 'GET', r)).status, 404, r);
  assert.equal((await chamar(env, 'POST', `/v1/g/${G}`)).status, 405);
  assert.equal((await chamar(env, 'GET', p)).status, 405);
});

test('quem some há 60 dias sai sozinho, e erro interno não conta detalhe', async () => {
  const env = ambiente();
  await chamar(env, 'PUT', `/v1/g/${G}/m/${M}`, { senha: SENHA, corpo: { b: B } });
  env.BD.cru.prepare('UPDATE linhas SET t = ?').run(Date.now() - 61 * 864e5);
  assert.equal((await (await chamar(env, 'GET', `/v1/g/${G}`)).json()).membros.length, 0);
  await chamar(env, 'PUT', `/v1/g/${G}/m/${'e'.repeat(32)}`, { senha: SENHA, corpo: { b: B } });
  assert.equal(env.BD.cru.prepare('SELECT COUNT(*) AS n FROM linhas').get().n, 1);
  const r = await chamar({ BD: { prepare() { throw new Error('segredo interno'); } } }, 'GET', `/v1/g/${G}`);
  assert.equal(r.status, 500);
  assert.ok(!(await r.text()).includes('segredo'));
});
