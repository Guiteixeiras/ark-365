# Guia de uso do Ark 365

Aplicativo Android que guarda tudo no celular. São dois arquivos do mesmo app, e um instala por cima do outro sem perder dados:

- **`Ark365.apk`**: tem o placar do grupo. Usa internet só pra isso (e pro código de barras), e só quando você usa.
- **`Ark365-sem-internet.apk`**: sem o placar e sem permissão de internet.

## Onde fica cada coisa

| Aba | O que tem |
|---|---|
| **Hoje** | A tela que abre: o bichinho, a nota do dia, os hábitos, o sono, o jejum, as refeições e a água |
| **Diário** | O ano em quadradinhos e o registro completo do dia: sentimentos, coisas boas e ruins, fotos, pergunta do dia |
| **Treino** | Rotinas, séries, descanso e recordes |
| **Progresso** | Relatórios, Metas, Memórias e, no APK com internet, o Grupo |
| **Engrenagem** | Todos os ajustes: dia 1, hábitos, metas de comida e água, lembretes, digital e backup |

Em **Ajustes → Mostrar no app** dá pra esconder o que você não usa: bichinho, jejum, código de barras, IA e placar. Nada é apagado; ligou de novo, volta como estava.

## 1. Instalar no celular (Android 11 ou mais novo)

1. Atualiza o **Android System WebView** e o **Chrome** na Play Store (o app usa esse motor pra desenhar as telas).
2. Liga o celular no computador pelo cabo, escolhe **Transferência de arquivos** e copia o APK pra pasta Download.
3. No celular, abre o **Gerenciador de Arquivos → Downloads** e toca no APK.
4. Ele vai avisar que a fonte é desconhecida: permite pro Gerenciador de Arquivos. Se o Play Protect perguntar se quer **enviar o app pra verificação**, pode recusar e tocar em *Instalar mesmo assim*.
5. Abre o app, coloca a digital e toca em **Começar meu desafio** (ou **Já tenho um backup**). Aceita a notificação quando ele pedir.

## 2. Deixar o lembrete das 21h confiável (só uma vez)

Celulares Xiaomi, Redmi e Poco seguram apps em segundo plano. Na **engrenagem → Lembrete e privacidade**:

1. Toca em **Início automático** e liga o Ark 365.
2. Toca em **Bateria**, entra em *Economia de bateria* e escolhe **Sem restrições**.

O aviso só toca se o dia ainda não tem nota, e não mostra nada do que você escreveu. Forçar a parada do app nas configurações cancela o aviso até você abrir de novo.

## 3. Grupo

Em **Progresso → Grupo**, escolhe um apelido e cola o convite. Aparecem: apelido, dia do desafio, dias seguidos, dias registrados, último dia com registro e treinos da semana (dá pra esconder). Mais nada.

O convite é a chave: quem tem, vê e entra. **Sair do grupo** apaga a sua linha do servidor. Pra criar o grupo, uma pessoa põe o [servidor](servidor/LEIA-ME.md) no ar. O texto pronto pra mandar pros amigos está em [MENSAGEM-AMIGOS.md](MENSAGEM-AMIGOS.md).

**Vinha do app Desafio 365?** O Ark 365 é outro app pro celular. No antigo, salva o backup; no Ark 365, toca em *Já tenho um backup* e importa; confere; e só então apaga o antigo.

## 4. Bichinho e comida

Na aba **Hoje**, escolhe o espiritozinho ou a foca e dá um nome. Ele tem quatro barras: **comida**, **água**, **energia** (treino e sono) e **alegria** (registrar o dia). Com 60 de cuidado ou mais, o dia conta como bem cuidado: assim ele cresce (filhote, jovem, adulto, lendário) e libera acessórios. Dois dias seguidos abaixo de 35 e ele adoece; sara com dois dias bem cuidados seguidos. Ele só conta a partir do dia em que foi adotado. Não quer bichinho? Toca em **Agora não**: a comida, a água e o jejum funcionam igual, e dá pra adotar depois em **Ajustes → Mostrar no app**.

Logo abaixo dele você dá a **nota do dia**, marca os **hábitos** e as **horas de sono** sem abrir o Diário. É o mesmo registro: aparece igual no Diário. Pra escrever mais, toca em **Escrever no diário**.

Pra registrar comida, toca em **+ Adicionar** na refeição:

- **Buscar:** 597 alimentos da Tabela TACO, com porções caseiras nos mais comuns.
- **Meus alimentos:** pra produto de marca (um chocolate, um salgadinho), copia uma vez os valores da tabela nutricional da embalagem. Depois é um toque.
- **Foto com IA:** o app copia um pedido; você abre o Claude, manda a foto do prato ou da embalagem com o pedido e traz a resposta. É estimativa, então confere.
- **Código de barras** (só no APK com internet): aponta a câmera pro código, deitado na faixa do meio, ou digita os números. O produto vem do Open Food Facts, uma base aberta feita por voluntários, então confere com a embalagem. Ele fica salvo em Meus alimentos e na próxima vez não precisa de internet. Se não achar, cadastra pelo rótulo e ele passa a reconhecer o código.
- **Recentes:** repete com um toque o que você já comeu.

Em **Ajustes → Comida e bichinho** dá pra pôr meta de calorias (tem uma calculadora) e de copos de água, e ligar os **lembretes**: refeições às 9h, 12h30 e 19h30 (só se ainda não registrou) e água às 11h, 15h e 18h (só se estiver atrasado). Os das refeições já vêm ligados quando você adota. Em **Cuidar do...**, no cartão do bichinho, ficam os acessórios, o nome e a troca de bichinho.

**Jejum intermitente:** na aba Hoje, toca em **Jejum intermitente**, escolhe 12, 14, 16, 18 ou 20 horas e toca em **Começar agora** (ou em *Comecei mais cedo* pra contar desde a última refeição). O celular avisa quando acaba. Se você registrar comida durante o jejum, ele pergunta se quer encerrar.

**Progresso → Relatórios:** a parte **Alimentação** mostra calorias por dia (com meta: laranja na meta, roxo acima, lilás abaixo), o que mais comeu, água e jejuns do período.

**Widget:** segura o dedo na tela inicial, toca em Widgets, procura **Ark 365** e arrasta o **Bichinho**. Ele mostra o bichinho como estava na última vez que você abriu o app.

## 5. Trazer seus dados do Claude

1. Na versão do Claude, no celular: **Diário → Ajustes e backup → Copiar backup**.
2. No app: **Já tenho um backup**, cola o texto e toca em **Importar texto**.
3. As fotos antigas não vêm no texto. No lugar delas aparece "foto não está neste aparelho": apaga o quadrinho e põe a foto de novo.

## 6. Análise com IA, sem pagar chave

Em **Progresso → Relatórios → Análise com IA**:

1. **Copiar pedido**, abre o Claude (ou outra IA), cola numa conversa nova e envia.
2. Copia a resposta inteira, volta no app e toca em **Colar resposta**.

O pedido leva os registros do período escolhido, metas, revisões e o seu porquê. Fotos e cartas não vão. Ao colar numa IA da internet, esse texto sai do celular. Pra não sair de casa, dá pra colar numa IA que roda no seu computador, como o Ollama.

## 7. O que protege seus dados

| Proteção | Como funciona |
|---|---|
| Rede fechada | No APK sem internet, o Android não deixa o app se conectar. No outro, só saem os números do placar, criptografados |
| Digital ou PIN | Pede ao abrir e depois de 30 segundos fora. Dá pra desligar nos ajustes |
| Tela escondida | Não aparece nos apps recentes nem em prints |
| Fora da nuvem | Não entra no backup do Google nem na troca de celular |
| Teclado | Pede modo anônimo, pra ele não aprender o que você escreve |
| Fotos | Ficam só dentro do app, reduzidas e sem a localização gravada |
| Voz | Transcreve no aparelho quando o celular sabe. Se não souber, avisa que o áudio passa pelo serviço de voz (Google) e pergunta antes |

O que ela **não** cobre: alguém que saiba o PIN do seu celular, e o que você mesmo colar ou salvar fora do app.

## 8. Backup

**Salvar backup com fotos** gera um arquivo onde você escolher. Coloca uma **senha**: com ela o arquivo (`.ark`) só abre com a senha, e se esquecer não tem como recuperar. Sem senha vira um `.zip` comum.

Faz um de vez em quando e guarda fora do celular: perdeu o celular ou desinstalou o app, é a única cópia.

**Backup automático:** nos Ajustes, em Backup, escolhe uma pasta e uma senha. Toda semana, ao abrir o app, ele salva ali um backup completo com senha e guarda os 4 mais novos. A pasta fica no celular: copia ela pro computador de vez em quando. Anota a senha fora do celular. O app também guarda sozinho os últimos 7 dias de textos (sem fotos) e oferece recuperar se o banco sumir.

## 9. Atualizar ou mexer no código

| Pasta | O que tem |
|---|---|
| `app/` | As telas e regras. Também rodam num navegador comum |
| `android/` | A parte do celular: janela, trava, alarme, voz, salvar arquivo |
| `android/chave/` | A assinatura do app e a senha dela. Só existe no seu computador, não vai pro repositório |
| `ferramentas/` | `apk.mjs` monta o aplicativo, `servidor.mjs` testa no computador, `icones.mjs` desenha os ícones |

- Gerar de novo: `node ferramentas/apk.mjs`. Precisa do JDK e das ferramentas do Android, com as pastas em `ferramentas/local.json`. Instalar por cima mantém os dados.
- **Guarda a pasta `android/chave` e não passa pra ninguém.** Sem ela, uma versão nova não instala por cima da antiga: seria preciso salvar backup, desinstalar e importar.
- Testar no computador: `node ferramentas/servidor.mjs` e abrir <http://localhost:4365>.

Fonte Archivo, licença SIL OFL (`app/fontes/OFL.txt`).
