# Ark 365 nativo: plano

O Ark 365 refeito do zero em Kotlin, como app Android de verdade. A versão atual (pasta `app/`) continua funcionando enquanto o novo é construído, e o novo importa o backup dela: nenhum dia se perde.

## Princípios

1. **O dia em um minuto.** Abrir, dar a nota, marcar o que fez, beber água, fechar. O resto é opcional.
2. **Nada sai do celular.** O app não pede a permissão de internet. O Android impede qualquer conexão.
3. **Cada coisa num lugar só.** Quatro abas e uma engrenagem. Configuração só nos Ajustes.
4. **Esconder o que não usa.** Bichinho, jejum, treino e fotos podem ser desligados nos Ajustes.

## O que entra na primeira versão

| Aba | O que tem |
|---|---|
| **Hoje** | Bichinho, nota do dia (1 a 5), hábitos, água, sono, jejum (quando estiver rodando) e o botão **Escrever o dia** |
| **Ano** | Os 365 quadradinhos pintados pela nota, busca em tudo que foi escrito e "neste dia" |
| **Treino** | Rotinas, séries com carga e repetições, timer de descanso, recordes e volume por semana |
| **Progresso** | Relatórios, metas com passos, memórias (marcos, dias marcantes, galeria), cartas pro futuro e revisão da semana |
| **Engrenagem** | Dia 1, hábitos, metas de água e sono, lembretes, digital ou PIN, backup, mostrar e esconder, bichinho |

**Escrever o dia** abre uma tela própria: sentimentos, coisas boas e ruins com o porquê, melhor momento, pergunta do dia, o que ajudou, o que não curti, anotação livre, fotos, peso e "dia marcante".

## O que fica de fora, por enquanto

Comida com calorias (tabela TACO), código de barras, placar com amigos e análise com IA. Podem voltar numa versão depois, se fizerem falta.

## Bichinho

- **Criaturas originais** desenhadas em pixel art, com expressões, crescimento (filhote, jovem, adulto, lendário) e acessórios: a Brasinha (bichinho de brasa com chaminha na cabeça), um cavaleirinho de elmo e a foca. São criações próprias, sem copiar personagem de ninguém.
- **Imagem sua:** nos Ajustes, dá pra escolher uma imagem do celular como bichinho. O app dá vida a ela (respira, pula quando você registra, fica pálida quando doente, dorme à noite, usa acessórios). Ela fica só no celular e no seu backup, nunca no repositório.
- **Do que ele precisa:** água, sono, treino e o registro do dia. Sem comida com calorias, a barra de comida sai.
- **Doença:** dois dias seguidos com pouco cuidado e ele adoece; sara com dois dias bem cuidados.
- **Widget** na tela inicial e **lembretes** de água, que tocam com o app fechado.

## Privacidade

| Decisão | Efeito |
|---|---|
| Sem permissão `INTERNET` | O Android não deixa o app se conectar a nada |
| `allowBackup=false` e regras de extração | Nada vai pro backup do Google nem pra outro celular |
| `BiometricPrompt` e `FLAG_SECURE` | Digital ou PIN pra abrir; tela escondida nos recentes e em prints |
| Teclado sem aprendizado | Os campos pedem ao teclado pra não aprender o que você escreve |
| Fotos reduzidas e sem localização | Guardadas só na área privada do app |
| Backup com senha | AES-256-GCM, chave por PBKDF2 com 600 mil iterações, no mesmo formato `.ark` da versão atual |

## Dados

- **Banco:** Room (SQLite) na área privada do app, que o Android já guarda criptografada.
- **Importar:** lê o backup da versão atual (`.ark` com senha, `.zip` com fotos, ou o texto `{desafio365:3, ...}`). Os campos de comida com calorias vêm junto e ficam guardados, mesmo sem tela por enquanto.
- **Exportar:** gera o mesmo formato, então os dados podem ir e voltar entre as duas versões.

## Tecnologia

- **Kotlin** com **Jetpack Compose** e Material 3, num tema próprio (roxo `#6324d6`, laranja `#ff6a1a`, fonte Archivo, claro e escuro).
- **Room** pro banco, **DataStore** pros ajustes, **AlarmManager** pros lembretes, **Glance** pro widget, **BiometricPrompt** pra trava.
- Código dividido por assunto: `hoje`, `diario`, `ano`, `treino`, `progresso`, `bichinho`, `ajustes`, `dados`, `backup`. Cada tela tem um `ViewModel`; as regras (cuidado do bichinho, relatórios, importação) ficam em Kotlin puro, com testes.
- Compila pela linha de comando com Gradle. O Android Studio é opcional, só pra quem quiser abrir o projeto.

## Etapas

Cada etapa termina num APK pra testar no celular. As oito estão prontas; falta testar tudo no celular.

1. **Base:** projeto, tema, navegação, banco e importação do backup atual.
2. **Hoje e Escrever o dia**, com fotos.
3. **Ano:** quadradinhos, busca e "neste dia".
4. **Bichinho:** criaturas, imagem própria, água, widget e lembretes.
5. **Treino.**
6. **Jejum.**
7. **Progresso:** relatórios, metas, memórias, cartas e revisão da semana.
8. **Acabamento:** trava, backup automático numa pasta, esconder o que não usa, exportar.

## Depois da primeira versão: um app que ajuda na hora

O app já registra bem o dia. A próxima parte é ele fazer alguma coisa pela pessoa no momento em que ela precisa. O fio é a chama do bichinho, que se acende todo dia, sem sequência pra perder.

1. **Manhã (pronta):** cinco passos curtos no alto da aba Hoje, das 4h ao meio-dia. Os passos ficam no dia, no campo `am` do backup (o app antigo ignora).
2. **Caminho (pronto):** o ano como uma trilha com 12 fogueiras, uma a cada 25 dias registrados. Num dia sem registro, o bichinho acampa e espera. Fica na aba Ano, ao lado dos quadradinhos, e é calculado dos dias: não guarda nada novo no backup.
3. **Me anima (pronto):** um botão no alto das abas que dá um gás com as coisas boas da própria pessoa e sugere uma coisa pequena pra fazer na hora. Não guarda nada.
4. **Despertador (pronto, falta testar no celular):** para com luz ou agachamentos, usando os mesmos medidores da Manhã. Fica nos Ajustes, desligado até a pessoa ligar, e a configuração fica só no celular. Ainda não toca se o celular reiniciar de madrugada e ninguém desbloquear a tela.
5. **Pausa** antes de abrir uma rede social. Pede uma permissão forte do Android, então fica por último e desligada.

## Trocar pro app novo

O app final se chama "Ark 365" (`app.ark365`), com a mesma chave do app antigo e um código de versão acima de qualquer um dele, então instala por cima. Pra trocar:

1. No app antigo, salvar um backup com fotos (Ajustes, Backup).
2. Instalar o app final por cima do antigo.
3. Na primeira abertura, tocar em **Trazer do app antigo**: ele lê a cópia sem fotos que o app antigo guardava sozinho em `files/copias`. Depois, importar o backup pra trazer as fotos.

O que continua depois da troca: o ícone (mesma tela principal, `app.ark365.MainActivity`) e o widget (mesmo nome de classe, `app.ark365.Widget`). O canal de notificação antigo é apagado. Os dados do app antigo ficam guardados na área privada, sem uso: se algo der errado, uma versão do app antigo com código maior ainda consegue abri-los.

Pra testar uma versão nova sem mexer na que está em uso: `./gradlew assembleRelease -Pteste` gera o "Ark 365 novo" (`app.ark365.nativo`), que instala ao lado.
