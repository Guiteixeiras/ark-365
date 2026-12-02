// Gera os backups de teste do app novo (nativo/) com o código do app atual: o zip e a senha
// saem do próprio app/plataforma.js. Assim o teste prova que o app novo abre o que o atual salva.
// Uso: node ferramentas/fixture-backup.mjs
import fs from 'node:fs';
import path from 'node:path';

const RAIZ = path.join(import.meta.dirname, '..');
const DESTINO = path.join(RAIZ, 'nativo/app/src/test/resources');
const fonte = fs.readFileSync(path.join(RAIZ, 'app/plataforma.js'), 'utf8');
const ini = fonte.indexOf('/* ---------- zip sem compressão'), fim = fonte.indexOf('/* ---------- lembrete');
if (ini < 0 || fim < 0) throw new Error('não achei o zip e a senha em app/plataforma.js');
const plat = new Function(fonte.slice(ini, fim) + '; return { zipar, trancar, destrancar };')();

export const SENHA = 'Senha de teste ção ✓';

// dados fictícios, com casos que a limpeza precisa tratar
const backup = {
  desafio365: 3,
  settings: { start: '2026-11-01', habits: ['Academia', 'Ler'], why: 'Terminar o ano bem', seen: [7], rest: 90, pet: { esp: 'foca', nome: 'Bolota', acc: '', desde: '2026-11-01' }, kcal: 2000, agua: 8, jejum: null, jejumH: 16, ocultos: [] },
  entries: {
    '2026-11-20': {
      r: 4, h: { Academia: true, Ler: false },
      good: ['item antigo só texto', { t: 'Treino de perna', m: 'disciplina', w: 'Queria bater a meta' }],
      bad: [{ t: 'Dormi tarde', m: 'impulso', w: '' }, { t: '' }],
      f: ['feliz', 'inventado'], ph: ['f1a2b3c4', '../fora'], sleep: '7.5', kg: 70.04,
      best: 'Pôr do sol', pq: 'Pelo que você é grato hoje?', pa: 'Pela família', star: true,
      helped: 'Água', disliked: 'Celular', note: 'Coração ção ✓',
    },
    '2026-11-21': { r: 0, good: [] },
    'não-é-data': { r: 5 },
    '2026-11-22': {
      w: { n: 'Treino A', ex: [{ n: 'Supino', s: [{ kg: 60, r: 8, d: true }] }], note: '', st: 0, en: 0 },
      c: { m: { cafe: [{ n: 'Pão francês', q: '1 unidade', g: 50, k: 150, p: 4, cb: 29, gd: 1.5, f: '' }], almoco: [], lanche: [], jantar: [] }, a: 3 },
    },
    '2026-11-23': { r: 9, sleep: 30, kg: 10 },
  },
  goals: [{ id: 'g1', title: 'Correr 5 km', why: '', notes: '', by: '', habit: 'Academia', done: false, steps: [{ t: '2 km', d: true }] }],
  extra: {
    routines: [], reviews: [], exmeta: {}, alimentos: [],
    letters: [{ id: 'c1', at: '2026-11-20', t: 'Oi, eu do futuro', open: '2027-03-01', sur: false, op: '' }],
    jejuns: [{ ini: 1763600000000, fim: 1763657600000, h: 16 }],
  },
};

const foto = new TextEncoder().encode('\xFF\xD8 foto de teste \xFF\xD9');
const zip = await plat.zipar([
  { nome: 'backup.json', blob: new Blob([JSON.stringify(backup)], { type: 'application/json' }) },
  { nome: 'fotos/2026-11-20_f1a2b3c4.jpg', blob: new Blob([foto]) },
  { nome: 'fotos/2026-11-20_naousada.jpg', blob: new Blob([foto]) },
  { nome: '../fora.jpg', blob: new Blob([foto]) },
]);
const ark = await plat.trancar(zip, SENHA);

// confere que o próprio app atual abre o que gerou
const volta = await plat.destrancar(ark, SENHA);
if (volta.size !== zip.size) throw new Error('o app atual não abriu o próprio backup');

fs.mkdirSync(DESTINO, { recursive: true });
fs.writeFileSync(path.join(DESTINO, 'backup-teste.json'), JSON.stringify(backup));
fs.writeFileSync(path.join(DESTINO, 'backup-teste.zip'), Buffer.from(await zip.arrayBuffer()));
fs.writeFileSync(path.join(DESTINO, 'backup-teste.ark'), Buffer.from(await ark.arrayBuffer()));
fs.writeFileSync(path.join(DESTINO, 'foto-teste.jpg'), foto);
console.log('ok: backup-teste.json, .zip e .ark em', path.relative(RAIZ, DESTINO));
