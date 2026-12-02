// Confere que o app atual abre o backup salvo pelo app novo (nativo/).
// O arquivo sai do teste ExportadorTest; aqui ele é aberto com o próprio código do app atual.
// Uso: node ferramentas/confere-backup-novo.mjs
import fs from 'node:fs';
import path from 'node:path';

const RAIZ = path.join(import.meta.dirname, '..');
const arquivo = path.join(RAIZ, 'nativo/app/build/backup-do-app-novo.ark');
if (!fs.existsSync(arquivo)) throw new Error('rode antes: cd nativo && ./gradlew testDebugUnitTest');

globalThis.self = globalThis; // o código do app atual roda no navegador
const fonte = fs.readFileSync(path.join(RAIZ, 'app/plataforma.js'), 'utf8');
const ini = fonte.indexOf('/* ---------- zip sem compressão'), fim = fonte.indexOf('/* ---------- lembrete');
const plat = new Function(fonte.slice(ini, fim) + '; return { deszipar, temSenha, destrancar };')();

const ark = new Blob([fs.readFileSync(arquivo)]);
if (!(await plat.temSenha(ark))) throw new Error('o app atual não reconheceu a senha');
const zip = await plat.destrancar(ark, 'Senha de teste ção ✓');
const itens = await plat.deszipar(zip);
const backup = JSON.parse(await itens.get('backup.json').text());

const confere = (ok, msg) => { if (!ok) throw new Error(msg); console.log('ok:', msg); };
confere(backup.desafio365 === 3, 'formato desafio365:3');
confere(backup.settings.start === '2026-11-01', 'ajustes com o Dia 1');
confere(JSON.stringify(Object.keys(backup.entries)) === '["2026-11-20","2026-11-22"]', 'os dois dias com registro');
const dia = backup.entries['2026-11-20'];
confere(dia.r === 4 && dia.good[0].t === 'item antigo só texto' && dia.note === 'Coração ção ✓', 'nota, coisas boas e acentos');
confere(backup.entries['2026-11-22'].w.ex[0].n === 'Supino', 'treino guardado como veio');
confere(Array.isArray(backup.extra.routines) && backup.extra.letters[0].t === 'Oi, eu do futuro', 'rotinas e cartas');
const foto = Buffer.from(await itens.get('fotos/2026-11-20_f1a2b3c4.jpg').arrayBuffer());
confere(foto.equals(fs.readFileSync(path.join(RAIZ, 'nativo/app/src/test/resources/foto-teste.jpg'))), 'foto igual, no lugar certo');
