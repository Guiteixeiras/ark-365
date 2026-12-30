# Ark 365

Diário de um desafio de 365 dias, para Android. Um quadradinho por dia, pintado pela nota que você dá. Junta diário, treino, metas, relatórios e memórias num app só. O diário fica **só no celular**. Um placar opcional deixa um grupo de amigos ver quem está firme, com os números **criptografados de ponta a ponta**.

<p>
  <img src="docs/inicio.jpg" width="200" alt="Tela inicial">
  <img src="docs/hoje.jpg" width="200" alt="Aba Hoje com o bichinho">
  <img src="docs/hoje-dia.jpg" width="200" alt="Nota do dia, jejum e comida na aba Hoje">
  <img src="docs/diario.jpg" width="200" alt="Ano em quadradinhos">
  <img src="docs/relatorios.jpg" width="200" alt="Relatórios e recomendações">
  <img src="docs/treino.jpg" width="200" alt="Treino e recordes">
</p>

*As imagens usam os dados fictícios do modo exemplo.*

## O que faz

Quatro abas e uma engrenagem: **Hoje** (o essencial do dia), **Diário**, **Treino** e **Progresso** (relatórios, metas, memórias e grupo). Toda configuração fica nos **Ajustes**, onde dá pra esconder o que a pessoa não usa, até o bichinho.

- **Hoje:** a tela que abre. O bichinho, a nota do dia, os hábitos, o sono, o jejum, as refeições e a água num lugar só.
- **Diário:** nota do dia, sentimentos, hábitos, coisas boas e ruins com o porquê de cada uma, fotos, sono, peso e pergunta do dia.
- **Treino:** rotinas, séries, sugestão de carga, timer de descanso, recordes e volume por semana.
- **Relatórios:** padrões e recomendações calculados no próprio aparelho.
- **Metas e memórias:** passos e prazos, marcos, cartas para o futuro e revisão semanal.
- **Bichinho:** um espiritozinho mascarado ou uma foca (pixel art original) que fica bem quando você come, bebe água, treina, dorme e registra o dia. Evolui com os dias bem cuidados, ganha acessórios e adoece depois de dois dias largado. Tem **widget** na tela inicial e **lembretes** de refeição e de água que tocam com o app fechado.
- **Comida:** refeições com calorias e proteína pela Tabela TACO (597 alimentos, sem internet), produtos de marca cadastrados pelo rótulo, foto do prato lida pela IA por copiar e colar, e copos de água.
- **Jejum intermitente:** cronômetro de 12 a 20 horas, aviso do celular quando acaba e histórico.
- **Código de barras:** leitor próprio de EAN-13, EAN-8 e UPC-A, sem biblioteca. O produto vem do [Open Food Facts](https://world.openfoodfacts.org) e fica salvo pra próxima vez.
- **Relatório da alimentação:** calorias por dia, dias na meta, o que mais comeu, água e jejuns.
- **Grupo (opcional):** placar com sequência, dias registrados e treinos da semana de cada amigo.

## Privacidade como requisito

| Decisão | Efeito |
|---|---|
| Dois APKs, com a mesma chave | `Ark365-sem-internet.apk` nem pede `INTERNET`: o Android impede a conexão. `Ark365.apk` pede só por causa do placar |
| `setBlockNetworkLoads` e CSP só com `'self'` | As telas nunca acessam a rede, em nenhum dos dois |
| Uma única porta de saída (`Rede.java`) | Só https, só o caminho do placar, pacote de até 1,4 KB, sem seguir desvio e sem revelar o modelo do celular |
| Placar com AES-256-GCM, chave por HKDF a partir do convite | O servidor guarda pacotes do mesmo tamanho que não sabe abrir. Pacote trocado ou adulterado é descartado |
| Nada é enviado antes de entrar num grupo | Quem não usa o placar não gera nenhum acesso |
| Código de barras pela mesma porta | Só sai o número do código, e só quando o produto ainda não está nos seus alimentos. A câmera só existe no APK com internet |
| `allowBackup=false` e regras de extração | Nada vai para o backup do Google nem para outro celular |
| `BiometricPrompt` e `FLAG_SECURE` | Digital ou PIN para abrir, conteúdo escondido nos recentes e em prints |
| Backup com senha | AES-256-GCM em blocos, chave por PBKDF2-SHA-256 com 600 mil iterações |
| Foto recriada antes de salvar | A localização gravada na imagem se perde |

A **análise com IA** funciona sem chave e sem servidor, por copiar e colar: o app monta o pedido, a pessoa leva para a IA que quiser e traz o JSON de volta, que é validado antes de aparecer.

## Como é feito

- **Telas:** HTML, CSS e JavaScript puro, sem framework.
- **Dados:** IndexedDB, com uma cópia automática dos textos na área privada do app e backup semanal com senha numa pasta escolhida pela pessoa.
- **Android:** Java com a API do sistema, sem bibliotecas de terceiros. Um WebView carrega as telas de dentro do APK.
- **Montagem:** um script Node chama `aapt2`, `javac`, `d8` e `apksigner` direto, sem Gradle. Cada APK tem pouco mais de 300 KB.
- **Placar:** Cloudflare Worker com D1 ([servidor/](servidor/LEIA-ME.md)), cerca de 80 linhas.
- **Também roda no navegador** como PWA, com service worker e uso offline.

| Arquivo | Papel |
|---|---|
| `app/app.js` | Telas e regras |
| `app/banco.js` | IndexedDB e regra do lembrete |
| `app/plataforma.js` | Fotos, voz, IA, zip e criptografia |
| `app/nativo.js` ↔ `android/.../Ponte.java` | Ponte entre a página e o celular |
| `android/.../MainActivity.java` | Janela, WebView e trava |
| `android/.../Lembrete.java`, `Regra.java` | Lembretes (dia, refeições, água) com um alarme só agendado por vez |
| `android/.../Widget.java` | Widget do bichinho |
| `app/placar.js`, `android/.../Rede.java` | Criptografia do grupo e a porta de rede (placar e produtos) |
| `app/codigo.js` | Leitor de código de barras: bordas com fração de pixel e decodificação por soma de barra e espaço, que aguenta borrão |
| `servidor/src/placar.js` | Servidor do placar |
| `app/bichinho.js` | Desenhos e regras do bichinho (humor, doença, evolução) |
| `app/dados/alimentos.js` | Tabela TACO convertida por `ferramentas/taco.mjs` |
| `testes/` | Leitor de código de barras, bichinho, tabela de alimentos, servidor, criptografia, adulteração, limites e a rede em Java |
| `ferramentas/apk.mjs` | Gera e assina o APK |

## Versão nativa em Kotlin

O app foi refeito do zero em [nativo/](nativo/PLANO.md): Kotlin, Jetpack Compose, Room e nenhuma permissão de internet. O [plano](nativo/PLANO.md) diz o que entra, as telas e as etapas. A versão nativa substitui a versão acima no celular: instala por cima dela, com o mesmo pacote e a mesma chave, e traz os dados pelo backup ou pela cópia que a versão antiga deixa no aparelho.

- **Etapa 1 (pronta):** projeto, tema, as quatro abas, banco e importação dos três formatos de backup do app atual.
- **Etapa 2 (pronta):** aba Hoje (nota, hábitos, sono e dias anteriores) e a tela Escrever o dia, com campos que se salvam sozinhos, fotos reduzidas e regravadas sem localização, e um pedido a todo teclado pra não aprender o que é digitado.
- **Etapa 3 (pronta):** aba Ano com os quadradinhos pintados pela nota (do mês atual pra trás), busca sem acento em tudo que foi escrito, com o trecho marcado, e "neste dia".
- **Etapa 4 (pronta):** bichinho com quatro espécies em pixel art (o espiritozinho e a foca do app atual, mais a Brasinha, um bichinho de brasa com chaminha na cabeça, e um cavaleirinho de elmo, todos desenhos próprios) ou uma imagem escolhida pela pessoa, que fica só no celular. Cuida de água, energia e alegria, adoece, sara, cresce e ganha acessórios. Água na aba Hoje, widget e lembretes (o do dia e os de água) com um alarme só agendado por vez.
- **Etapa 5 (pronta):** treino com rotinas, séries (normal, aquecimento, drop set e até a falha), cardio em minutos e km, coluna "Anterior", sugestão de carga, recorde por 1RM estimado, timer de descanso que vibra e apita, séries por grupo na semana, quadro de recordes com a evolução e volume das últimas 8 semanas.
- **Etapa 6 (pronta):** jejum intermitente de 12 a 20 horas, começando agora ou desde a última refeição, com cronômetro, aviso do celular quando acaba e histórico no mesmo formato do app atual.
- **Etapa 7 (pronta):** aba Progresso com relatórios (nota por dia, motivos, sentimentos, sono, peso, dia da semana, hábitos, o que se repetiu, água e jejum), até seis recomendações calculadas no aparelho, metas com passos, prazo e hábito ligado, marcos com resumo, dias marcantes, galeria, cartas pro futuro e revisão da semana. Nos Ajustes: Dia 1, porquê e hábitos.
- **Etapa 8 (pronta):** trava com digital ou PIN (tela escondida nos recentes e em prints), salvar backup com fotos (zip, ou .ark com senha), backup automático semanal numa pasta escolhida guardando os 4 mais novos, e esconder o bichinho, o jejum ou a aba Treino.
- **Troca (pronta):** o app final usa o pacote `app.ark365` e um código de versão acima de qualquer um da versão antiga, então instala por cima dela. Na primeira abertura, ele acha a cópia sem fotos que a versão antiga guardava sozinha (`files/copias`) e oferece trazer os dados dela; as fotos vêm do backup. O widget do bichinho mantém o nome de classe antigo pra continuar na tela.
- **Manhã (pronta):** das 4h ao meio-dia, a aba Hoje abre com cinco passos curtos: luz, água, dez agachamentos, vinte minutos longe do celular e o porquê da pessoa. O bichinho começa apagado e acende a cada passo; um só já vale a manhã, e a conta nunca volta pro zero. O sensor de luz confirma a luz do dia e o acelerômetro conta os agachamentos com o celular no peito, sem pedir permissão nenhuma. O contador é Kotlin puro, testado com movimentos simulados (cinco ritmos, sensor descalibrado, celular torto, caminhada). Todo passo também pode ser marcado à mão.

<img src="docs/manha.png" width="560" alt="A Brasinha acendendo: apagada, e com um a cinco passos da manhã">
- **Me anima (pronto):** um botão no alto das abas pra quando falta gás. O bichinho acende na hora e mostra uma faísca por vez, tirada do que a própria pessoa registrou: o porquê dela, fotos e momentos de dias bons, o que ajudou, o quanto já andou e as vezes em que um dia ruim virou um dia bom. Frases curtas só completam, principalmente no começo. Embaixo, uma coisa pequena pra fazer na hora. Tudo é montado no aparelho.
- **Caminho (pronto):** o ano como uma trilha, na aba Ano. Cada dia registrado é um passo, da cor da nota; num dia sem registro o bichinho acampa e espera, e nada volta pro zero. São 12 paisagens, da Clareira ao Topo, com uma fogueira a cada 25 passos que guarda os melhores momentos e fotos daquele trecho. As 12 cabem em 300 passos, então o ano tem 65 dias de folga. O mapa inteiro é pixel art desenhada por código (Kotlin puro, sem imagem pronta) e escurece de noite, menos em volta do fogo.

<img src="docs/caminho.png" width="640" alt="A trilha do ano em quatro pedaços, da Clareira ao Topo, com a Brasinha no meio do caminho">
- **Despertador (pronto, falta testar no celular):** para com luz do dia ou dez agachamentos, os mesmos medidores da Manhã, e o que tirou a pessoa da cama já acende o primeiro passo do dia. O som começa baixo e sobe em 40 segundos, abaixa enquanto ela se mexe e tem duas sonecas de cinco minutos. Sempre dá pra parar segurando o dedo por cinco segundos, sem depender de sensor. A tela aparece por cima do bloqueio e não mostra nada do diário.

<img src="docs/bichinhos-novos.png" width="480" alt="As quatro espécies e as expressões: normal, feliz, triste, dormindo e doente">

- Os dois apps leem os backups um do outro: os testes do app novo abrem arquivos gerados pelo código do app atual, e `ferramentas/confere-backup-novo.mjs` abre com o código do app atual o backup que o app novo salva.
- O backup com senha foi reescrito em Kotlin (AES-256-GCM em pedaços, PBKDF2 feito à mão pra tratar acentos igual ao navegador). Os testes abrem arquivos gerados pelo **próprio código do app atual** (`ferramentas/fixture-backup.mjs`), então os dois lados ficam presos ao mesmo formato.
- Revisado com as [skills oficiais de Android do Google](https://github.com/android/skills) (permissões, comunicação entre telas, desempenho do Compose e R8). O que se mexe o tempo todo na tela, como o bichinho respirando, só move uma camada já desenhada, e os relógios param quando o app sai da frente. A limpeza de fotos soltas não apaga nada se algum dia não puder ser lido, e um backup que para no meio é apagado em vez de tomar o lugar de um bom.

```
cd nativo
./gradlew testDebugUnitTest assembleRelease
```

Isso gera o app final ("Ark 365", substitui a versão antiga). Com `-Pteste` sai o "Ark 365 novo" (`app.ark365.nativo`), que instala ao lado, pra testar uma versão sem mexer na que está em uso.

Precisa do JDK 17 ou mais novo e do Android SDK (platform 37.2 e build-tools 36) indicado em `nativo/local.properties`. Ícones de traço do [Tabler Icons](https://tabler.io/icons) (MIT).

## Rodar

No navegador:

```
node ferramentas/servidor.mjs
```

Testes (Node 22 ou mais novo; os de Java precisam do JDK):

```
node --test testes/
```

Para gerar os APKs, crie `ferramentas/local.json` com as pastas do Android SDK (build-tools e platform 36) e do JDK:

```json
{ "android": "pasta/do/sdk", "java": "pasta/do/jdk" }
```

```
node ferramentas/apk.mjs
```

A chave de assinatura é criada na primeira vez em `android/chave`, que fica fora do repositório.

O [guia de uso](GUIA.md) explica instalação, lembrete, backup e IA. Fonte Archivo sob a [SIL OFL](app/fontes/OFL.txt). Composição dos alimentos: *Tabela Brasileira de Composição de Alimentos (TACO), 4ª edição revisada e ampliada*, NEPA/UNICAMP, Campinas, 2011, convertida para CSV pelo projeto [raulfdm/taco-api](https://github.com/raulfdm/taco-api) (MIT). As porções caseiras são aproximações deste projeto. Dados de produtos: Open Food Facts, sob a licença ODbL.
