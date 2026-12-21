# Autenticação

Toda a sessão vive em cookies `HttpOnly`, que o JavaScript não consegue ler (ADR 004). Assim, mesmo que uma falha de XSS rode código malicioso na página, ele não consegue roubar o token.

## As peças

| Peça | Onde | Papel |
| --- | --- | --- |
| `AuthController` | backend | Endpoints de login, refresh, logout e CSRF; grava e apaga os cookies |
| `AuthService` | backend | Confere senha, cria e roda os refresh tokens, detecta reuso |
| `TokenService` | backend | Gera o JWT, gera tokens aleatórios e calcula hash |
| `SecurityConfig` | backend | Diz o que é público, de onde vem o token e quem o transforma em usuário |
| `CurrentUserConverter` | backend | Busca o usuário no banco a cada requisição e monta o `CurrentUser` (ADR 009) |
| `SessionRevocationListener` | backend | Revoga os refresh tokens quando o acesso de alguém muda |
| `RefreshToken` | backend | Entidade do refresh token (só o hash fica no banco) |
| `next.config.ts` | front | Repassa `/api/*` para o backend |
| `src/lib/api/client.ts` | front | Envia o CSRF e renova a sessão em caso de 401 |
| `src/proxy.ts` | front | Manda para `/login` quem não tem sessão |

## Os cookies

| Cookie | Conteúdo | Validade | Path | Por que esse path |
| --- | --- | --- | --- | --- |
| `access_token` | JWT só com o id do usuário | 15 min | `/` | Vai em toda chamada da API |
| `refresh_token` | Texto aleatório | 30 dias | `/api/auth` | Só vai para os endpoints de sessão; diminui a exposição |
| `has_session` | `1` | 30 dias | `/` | Só para o `proxy.ts` saber que existe sessão |
| `XSRF-TOKEN` | Token CSRF | sessão | `/` | Lido pelo JS e devolvido no header |

Todos são `SameSite=Lax` (o navegador não manda em requisições POST vindas de outro site) e `Secure` em produção (só via https).

**Access curto, refresh longo:** sozinho, um JWT não pode ser "cancelado" antes de vencer: a assinatura continua válida. Por isso ele dura só 15 minutos, e o refresh, que fica no banco, pode ser revogado a qualquer momento. Desde a F1 o backend também confere o usuário no banco a cada requisição (veja abaixo), então desativar alguém vale na hora mesmo com um access ainda dentro da validade.

## Login

```mermaid
sequenceDiagram
    participant B as Navegador
    participant N as Next (rewrite /api)
    participant A as Backend

    B->>N: GET /api/auth/csrf
    N->>A: repassa
    A-->>B: Set-Cookie XSRF-TOKEN
    B->>N: POST /api/auth/login + header X-XSRF-TOKEN
    N->>A: repassa (com cookies)
    A->>A: confere CSRF, e-mail, senha e usuário ativo
    A->>A: gera JWT e refresh; salva hash do refresh
    A-->>B: 200 UserResponse + Set-Cookie (access, refresh, has_session)
```

Detalhes do `AuthService.login`:

- E-mail inexistente, senha errada, usuário inativo e e-mail mal formatado dão **a mesma resposta** (`INVALID_CREDENTIALS`). Assim ninguém descobre quais e-mails estão cadastrados tentando logar.
- A senha é conferida com `passwordEncoder.matches`, que usa BCrypt. A senha nunca é guardada, só o hash.
- O refresh token é 32 bytes aleatórios (`SecureRandom`). No banco vai só o SHA-256 dele: se o banco vazar, os hashes não servem como cookie.

## Requisições autenticadas

`SecurityConfig` configura o Spring como **resource server**: ele valida tokens que recebe.

1. `accessTokenFromCookie()` busca o JWT no cookie `access_token`. O header `Authorization` é ignorado de propósito.
2. O `JwtDecoder` confere a assinatura (HS256 com o `JWT_SECRET`) e a validade. Se falhar, a resposta é 401.
3. O `CurrentUserConverter` pega o id (`subject`) do token e chama `UserService.findCurrentUser(id)`. Se o usuário não existe ou está inativo, lança `InvalidBearerTokenException` e a resposta é 401. Se está ativo, monta um `CurrentUser` com id, perfil e unidades, **lidos do banco**, e a permissão `ROLE_<perfil>`, que é o que o `hasRole('ADMIN')` procura.
4. O controller recebe o `CurrentUser` em `@AuthenticationPrincipal CurrentUser user` e o repassa ao service.

```mermaid
sequenceDiagram
    participant B as Navegador
    participant F as Filtro JWT
    participant C as CurrentUserConverter
    participant DB as Postgres
    participant K as Controller

    B->>F: GET /api/units (cookie access_token)
    F->>F: assinatura e validade OK
    F->>C: Jwt (subject = id)
    C->>DB: SELECT usuário + unidades WHERE id = ?
    DB-->>C: ativo, MANAGER, [unidade A]
    C-->>F: CurrentUserAuthentication (ROLE_MANAGER)
    F->>K: requisição autenticada
```

**Por que buscar no banco toda vez (ADR 009):** é o único jeito de "cancelar" um JWT antes de ele vencer. O custo é uma consulta por chave primária, com as unidades no mesmo `SELECT` (`@EntityGraph`). Em troca, desativar alguém ou mudar o perfil vale na próxima requisição.

**Revogação das sessões:** desativar, mudar o perfil ou redefinir a senha publica o evento `UserAccessRevokedEvent`. O `SessionRevocationListener` (módulo auth) revoga todos os refresh tokens daquele usuário, na mesma transação. É um evento, e não uma chamada direta, porque o auth já depende do users (login); se o users chamasse o auth, os dois dependeriam um do outro.

## CSRF

**O ataque:** o navegador manda os cookies sozinho em qualquer requisição para o nosso domínio, inclusive as disparadas por outro site. Sem proteção, um site malicioso poderia fazer um formulário que posta em `/api/...` usando a sessão do usuário.

**A defesa ("double submit cookie"):** o backend grava o cookie `XSRF-TOKEN`, legível pelo JS. Em todo POST, PUT, PATCH e DELETE, o nosso front lê esse cookie e manda o mesmo valor no header `X-XSRF-TOKEN`. O backend confere se os dois batem. Um site malicioso não consegue ler os nossos cookies, então não consegue montar o header. GET não precisa, porque não deve alterar dados.

No backend isso é uma linha: `csrf(csrf -> csrf.spa())`. No front, `client.ts` cuida de buscar o cookie e mandar o header.

## Refresh

Quando o access vence, a API responde 401. O `client.ts` então:

1. Chama `POST /api/auth/refresh` (o navegador manda o `refresh_token`, porque o path bate).
2. Se der certo, recebe cookies novos e repete a requisição original.
3. Se falhar, a sessão acabou de vez: vai para `/login`.

Quando o refresh é recusado, o backend também apaga os cookies (inclusive o `has_session`). Sem isso, o `proxy.ts` acharia que ainda há sessão e mandaria quem chegou em `/login` de volta para `/inicio`, onde a API daria 401 de novo: um vaivém sem fim. Esse caso apareceu ao testar a desativação de um usuário logado.

Vários 401 ao mesmo tempo disparam um único refresh (a variável `refreshing` guarda a promessa em andamento).

**Rotação e detecção de reuso** (`AuthService.refresh`):

- Cada refresh **revoga o token usado** e emite um novo da mesma "família" (`family_id`).
- Se chegar um token **já revogado**, alguém está reutilizando um token antigo, o que indica roubo. A família inteira é revogada: tanto o ladrão quanto o dono precisam entrar de novo.
- `@Transactional(noRollbackFor = InvalidRefreshTokenException.class)`: normalmente uma exceção desfaz a transação. Aqui a revogação da família precisa ser gravada **mesmo** com o erro, senão a proteção não funcionaria.
- Em `/api/auth/*` o access token é ignorado (`accessTokenFromCookie` devolve `null`). Sem isso, um access vencido no cookie faria o filtro responder 401 antes de chegar ao refresh.

## Logout

Revoga o refresh no banco e manda os cookies com `Max-Age=0`, que faz o navegador apagá-los. Sair sem sessão também responde 204: o resultado final é o mesmo.

## `proxy.ts` e o cookie `has_session`

O `proxy.ts` roda no servidor do Next antes de renderizar uma página e redireciona:

- sem sessão e fora do `/login` → `/login`
- com sessão e no `/login` → `/inicio`

Ele não pode olhar o `refresh_token`, porque esse cookie só é enviado para `/api/auth`. E o `access_token` some em 15 minutos. Por isso existe o `has_session`: um marcador sem segredo, com a validade do refresh. Se alguém forjar esse cookie, só consegue ver a casca da página; qualquer dado vem da API, que exige o token de verdade.

**Esconder página no front é conveniência. Quem garante o acesso é o backend.**

## Usuário de dev

No perfil `dev`, o `DevSeed` cria `admin@easyinventory.local` com a senha de `SEED_ADMIN_PASSWORD`, se ainda não existir. Em produção não há usuário automático.
