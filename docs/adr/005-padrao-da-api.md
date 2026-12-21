# 005. Formato único de resposta da API

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
O legado embrulhava tudo num envelope `{ data }`, e o frontend tinha um interceptor só para desembrulhar. Os erros tinham formatos diferentes por endpoint.

## Decisão
- Recurso único: o próprio DTO (`record`), sem envelope.
- Lista: sempre `PageResponse<T>` (`content`, `page` começando em 0, `size`, `totalElements`, `totalPages`). Nunca o `Page` do Spring.
- Erro: `ProblemDetail` (RFC 9457) com `code` estável e, em validação, `errors` por campo.
- Tipos do frontend gerados do OpenAPI (`npm run api:types`), nunca escritos à mão.

## Consequências
- Entidade JPA nunca é serializada.
- Um componente de tabela paginada serve para todas as listas.
- O frontend decide o que fazer pelo `code`, não pelo texto da mensagem.
- Toda listagem recebe `Pageable`, mesmo as pequenas.
