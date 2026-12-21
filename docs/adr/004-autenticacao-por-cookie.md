# 004. Autenticação só por cookie HttpOnly

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
No legado o frontend guardava access e refresh token no `localStorage` e mandava `Authorization: Bearer`. Qualquer XSS conseguiria roubar a sessão.

## Decisão
- Access token (JWT HS256, 15 min) no cookie `access_token`, `Path=/`.
- Refresh token opaco e rotativo (30 dias) no cookie `refresh_token`, `Path=/api/auth`. No banco só o hash SHA-256. Reuso de um token já trocado revoga a família inteira.
- Cookie `has_session` (sem segredo, mesma validade do refresh, `Path=/`) só para o `proxy.ts` do Next saber se existe sessão, já que o `refresh_token` não é enviado para as páginas.
- Todos HttpOnly, `SameSite=Lax`, `Secure` em produção.
- CSRF "double submit": cookie `XSRF-TOKEN` legível pelo JS, devolvido no header `X-XSRF-TOKEN` em todo POST/PUT/PATCH/DELETE.
- O Next repassa `/api/*` ao backend (rewrite), então os cookies são first-party. O token no header `Authorization` é ignorado.

## Consequências
- Nenhum token acessível por JavaScript.
- Mais peças: CSRF, rewrite, refresh automático no cliente em caso de 401.
- O frontend nunca lê, guarda ou envia token manualmente.
