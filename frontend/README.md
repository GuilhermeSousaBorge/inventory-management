# Frontend do Easy Inventory

Next.js 16 (App Router) com TypeScript, Tailwind 4 e shadcn/ui. Gerenciador de pacotes: **npm**.

## Comandos

```bash
npm install
npm run dev         # app em http://localhost:3000
npm run lint        # Biome
npm run typecheck   # TypeScript
npm test            # Vitest
npm run build       # build de produção
npm run api:types   # gera src/lib/api/schema.d.ts a partir do OpenAPI do backend
```

O `api:types` precisa do backend rodando em `http://localhost:8080`. Rode de novo sempre que um endpoint ou DTO mudar e faça commit do `schema.d.ts` junto.

## Como o front fala com a API

O navegador só chama `/api/*` no próprio domínio, e o rewrite do `next.config.ts` repassa ao backend (`API_INTERNAL_URL`). Toda chamada passa por `src/lib/api/client.ts`, que cuida do CSRF e da renovação da sessão. Nenhum código do front lê ou guarda token (ADR 004).

Cada funcionalidade fica em `src/features/<nome>/` com `api.ts` (chamadas), `hooks.ts` (TanStack Query), `schemas.ts` (zod) e `components/`.
