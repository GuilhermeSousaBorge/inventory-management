# Estrutura do frontend

Next.js 16 com App Router, React 19 e TypeScript.

## Pastas

```text
src/
├── app/                      rotas (cada pasta com page.tsx vira uma URL)
│   ├── layout.tsx            HTML raiz, providers e toasts
│   ├── providers.tsx         QueryClientProvider (TanStack Query)
│   ├── page.tsx              "/" redireciona para /inicio
│   ├── (public)/login/       tela de login
│   └── (app)/                área logada; layout.tsx com cabeçalho e usuário
│       └── inicio/
├── features/<nome>/          tudo de uma funcionalidade
│   ├── api.ts                chamadas à API
│   ├── hooks.ts              hooks do TanStack Query
│   ├── schemas.ts            validação de formulário (zod)
│   └── components/           componentes da funcionalidade
├── components/ui/            componentes base do shadcn (Button, Input, Card, Form)
├── lib/
│   ├── api/client.ts         cliente HTTP (CSRF, refresh automático)
│   ├── api/errors.ts         ApiError
│   ├── api/schema.d.ts       tipos gerados do OpenAPI (não editar à mão)
│   ├── api/types.ts          atalho Schema<"NomeDoDto">
│   └── utils.ts              cn() para juntar classes do Tailwind
└── proxy.ts                  redireciona antes de renderizar
tests/                        testes do Vitest
```

**Pastas entre parênteses** (`(public)`, `(app)`) são *route groups*: organizam as rotas e permitem um `layout.tsx` por grupo sem aparecer na URL. `/login` e `/inicio` têm layouts diferentes por causa disso.

**Por feature, não por tipo:** tudo do login fica em `features/auth/`. Para entender ou apagar uma funcionalidade, basta olhar uma pasta.

## Como uma tela busca dados

```text
componente → hook (hooks.ts) → função da API (api.ts) → api() do client.ts → fetch("/api/...")
```

- `api.ts` só sabe a URL e o tipo: `me: () => api<User>("/me")`.
- `hooks.ts` liga isso ao **TanStack Query**, que guarda em cache, controla carregamento e erro e evita buscar o mesmo dado duas vezes. `useMe()` é um `useQuery`; `useLogin()` é um `useMutation`.
- O componente usa o hook: `const { data: user } = useMe()`.

`queryClient.setQueryData(meQueryKey, user)` no login preenche o cache com o usuário que o login já devolveu, então a área logada não precisa buscar de novo.

## O cliente HTTP (`lib/api/client.ts`)

Uma função `api<T>(path, init)` sobre o `fetch` nativo:

- Prefixa `/api`, que o `next.config.ts` repassa ao backend. O navegador nunca fala direto com a porta 8080.
- Em métodos que alteram dados, manda o header `X-XSRF-TOKEN` (busca o cookie antes, se ainda não existe).
- Em 401, renova a sessão uma vez e repete. Se não der, chama `onSessionExpired` (vai para `/login`).
- Resposta com erro vira `ApiError` com `status`, `code` e `fieldErrors`.

Detalhes do porquê estão em [autenticacao.md](autenticacao.md).

## Formulários

`react-hook-form` controla os campos; `zod` define as regras (`schemas.ts`); `zodResolver` liga os dois. O tipo do formulário sai do schema (`z.infer<typeof loginSchema>`), então regra e tipo nunca ficam diferentes.

Os componentes `Form`, `FormField`, `FormItem`, `FormLabel`, `FormControl` e `FormMessage` (shadcn) ligam cada campo ao seu rótulo e à mensagem de erro, com acessibilidade certa.

## Estilo

Tailwind 4 com as variáveis de cor do shadcn em `app/globals.css`. Componentes novos do shadcn são adicionados com `npx shadcn add <nome>` e ficam em `components/ui/`, editáveis.

## Lint e formatação

Biome faz as duas coisas (`npm run lint`, `npm run format`). A configuração está em `biome.json`.
