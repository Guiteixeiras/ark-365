# Servidor do placar

Um Cloudflare Worker com um banco D1, no plano grátis. Ele guarda um pacote criptografado por pessoa e não tem como abrir.

## Pôr no ar (uma vez)

1. Cria uma conta grátis em <https://dash.cloudflare.com>.
2. No painel, em **Workers & Pages**, a Cloudflare pede pra escolher um subdomínio `alguma-coisa.workers.dev`. **Escolhe um nome neutro**: ele aparece no convite do grupo.
3. Nesta pasta:

```
npx wrangler login
```

```
npx wrangler d1 create ark365
```

4. Copia o `database_id` que aparecer pra dentro do `wrangler.toml`.

```
npx wrangler deploy
```

5. O endereço que ele mostrar (`ark365-placar.alguma-coisa.workers.dev`) é o que você usa em **Grupo → Vou criar o grupo** no app.

## O que o servidor sabe

| Sabe | Não sabe |
|---|---|
| Que existe um grupo com N pessoas, por códigos aleatórios | Nome, apelido, números, datas |
| A hora da última atualização de cada código | Qualquer coisa do diário |
| | A chave do grupo, que só existe no convite |

A Cloudflare, como qualquer site, vê o endereço de internet (IP) de quem acessa. O registro de acessos do Worker vem desligado.

## Limites

Até 12 pessoas por grupo e 3 grupos (muda em `GRUPOS`, no `wrangler.toml`). Quem fica 60 dias sem atualizar sai sozinho.

## Testes

Na raiz do projeto:

```
node --test testes/
```
