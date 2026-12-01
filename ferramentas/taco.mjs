// Gera app/dados/alimentos.js a partir da Tabela TACO (ferramentas/taco/*.csv).
// Fonte: Tabela Brasileira de Composição de Alimentos (TACO), 4ª edição revisada e ampliada, NEPA/UNICAMP, 2011.
// A TACO permite reprodução total ou parcial citando a fonte. CSVs convertidos pelo projeto raulfdm/taco-api (MIT).
// Uso: node ferramentas/taco.mjs
import fs from 'node:fs';
import path from 'node:path';

const DIR = path.join(import.meta.dirname, 'taco'), SAIDA = path.join(import.meta.dirname, '..', 'app', 'dados', 'alimentos.js');

function csv(f) {
  const t = fs.readFileSync(path.join(DIR, f), 'utf8').replace(/^﻿/, '').replace(/\r/g, '');
  const linhas = [];
  let campo = '', linha = [], aspas = false;
  for (let i = 0; i < t.length; i++) {
    const c = t[i];
    if (aspas) { if (c === '"' && t[i + 1] === '"') { campo += '"'; i++; } else if (c === '"') aspas = false; else campo += c; }
    else if (c === '"') aspas = true;
    else if (c === ',') { linha.push(campo); campo = ''; }
    else if (c === '\n') { linha.push(campo); linhas.push(linha); linha = []; campo = ''; }
    else campo += c;
  }
  if (campo || linha.length) { linha.push(campo); linhas.push(linha); }
  const [cab, ...resto] = linhas.filter(l => l.length > 1);
  return resto.map(l => Object.fromEntries(cab.map((k, i) => [k, l[i]])));
}
const n = v => { const x = Number(String(v || '').replace(',', '.')); return Number.isFinite(x) ? Math.round(x * 10) / 10 : 0; };

// porções caseiras aproximadas (gramas), pros alimentos mais comuns
const PORCOES = [
  [/^Arroz, .*cozido/, [['colher de sopa', 25], ['escumadeira', 90]]],
  [/^Feijão, .*cozido/, [['concha', 140], ['colher de sopa', 20]]],
  [/^Macarrão, .*cozido|^Macarrão, trigo/, [['pegador', 110]]],
  [/^Pão, trigo, francês/, [['unidade', 50]]],
  [/^Pão, trigo, forma/, [['fatia', 25]]],
  [/^Pão, de queijo/, [['unidade média', 40]]],
  [/^Ovo, de galinha/, [['unidade', 50]]],
  [/^Banana/, [['unidade', 80]]],
  [/^Maçã/, [['unidade', 130]]],
  [/^Laranja/, [['unidade', 150]]],
  [/^Mamão/, [['fatia', 170]]],
  [/^Batata, inglesa/, [['unidade média', 140]]],
  [/^Batata, doce/, [['unidade média', 150]]],
  [/^Mandioca, cozida/, [['pedaço', 100]]],
  [/^Leite, de vaca/, [['copo (200 ml)', 206]]],
  [/^Iogurte/, [['pote', 170]]],
  [/^Café, infusão/, [['xícara', 50]]],
  [/^Queijo, minas/, [['fatia', 30]]],
  [/^Queijo, mozarela|^Queijo, prato/, [['fatia', 20]]],
  [/^Requeijão/, [['colher de sopa', 30]]],
  [/^Manteiga|^Margarina/, [['ponta de faca', 5], ['colher de chá', 5]]],
  [/^Açúcar/, [['colher de chá', 5], ['colher de sopa', 12]]],
  [/^Azeite|^Óleo/, [['colher de sopa', 8]]],
  [/^Frango, peito/, [['filé', 100]]],
  [/^Carne, bovina/, [['bife', 100]]],
  [/^Farinha, de mandioca|^Farofa/, [['colher de sopa', 15]]],
  [/^Tapioca|^Beiju/, [['unidade', 60]]],
  [/^Cuscuz/, [['fatia', 100]]],
  [/^Refrigerante/, [['lata (350 ml)', 350], ['copo (200 ml)', 200]]],
  [/^Suco/, [['copo (200 ml)', 200]]],
  [/^Cerveja/, [['lata (350 ml)', 350]]],
  [/^Chocolate/, [['quadradinho', 5], ['barra pequena', 25]]],
  [/^Biscoito/, [['unidade', 6]]],
  [/tipo chips/, [['pacote pequeno', 25], ['punhado', 10]]],
  [/^Pizza/, [['fatia', 110]]],
  [/^Pastel/, [['unidade', 80]]],
  [/^Coxinha|^Salgado/, [['unidade', 80]]],
];

const cats = Object.fromEntries(csv('categories.csv').map(c => [c.id, c.name]));
const nut = Object.fromEntries(csv('nutrients.csv').map(x => [x.foodId, x]));
const itens = csv('food.csv').map(f => {
  const x = nut[f.id] || {}, nome = f.name.trim();
  const p = PORCOES.find(([r]) => r.test(nome));
  return [Number(f.id), nome, Number(f.categoryId), n(x.kcal), n(x.protein), n(x.carbohydrates), n(x.lipids), n(x.dietaryFiber), p ? p[1] : 0];
}).filter(x => x[1]);

// alguns valores que conheço da TACO, pra garantir que a conversão está certa
const confere = [['Arroz, tipo 1, cozido', 128], ['Feijão, carioca, cozido', 76], ['Banana, prata, crua', 98], ['Pão, trigo, francês', 300]];
for (const [nome, kcal] of confere) {
  const a = itens.find(x => x[1] === nome);
  if (!a || a[3] !== kcal) throw new Error('valor diferente do esperado: ' + nome + ' ' + (a && a[3]));
}

const js = `/* Tabela Brasileira de Composição de Alimentos (TACO), 4ª edição revisada e ampliada.
   NEPA/UNICAMP, Campinas, 2011. Reprodução permitida citando a fonte. Gerado por ferramentas/taco.mjs.
   Cada item: [id, nome, categoria, kcal, proteína g, carboidrato g, gordura g, fibra g, porções] por 100 g.
   Porções caseiras são aproximadas e não fazem parte da TACO. */
self.TACO = ${JSON.stringify({ fonte: 'TACO 4ª ed. (NEPA/UNICAMP, 2011)', categorias: cats, itens })};
`;
fs.mkdirSync(path.dirname(SAIDA), { recursive: true });
fs.writeFileSync(SAIDA, js);
console.log(itens.length + ' alimentos, ' + itens.filter(x => x[8]).length + ' com porção caseira, ' + Math.round(js.length / 1024) + ' KB');
