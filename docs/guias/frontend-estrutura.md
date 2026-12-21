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
│   └── (app)/                área logada; layout.tsx com menu e usuário
│       ├── inicio/
│       ├── unidades/ usuarios/ categorias/ fornecedores/ ingredientes/
│       └── minha-conta/
├── features/<nome>/          tudo de uma funcionalidade
│   ├── api.ts                chamadas à API
│   ├── hooks.ts              hooks do TanStack Query
│   ├── schemas.ts            validação de formulário (zod)
│   └── components/           componentes da funcionalidade
├── components/ui/            componentes base do shadcn (Button, Input, Dialog, Table...)
├── components/resource/      peças das telas de cadastro (veja abaixo)
├── components/app-nav.tsx    menu da área logada, filtrado por perfil
├── lib/
│   ├── api/client.ts         cliente HTTP (CSRF, refresh automático)
│   ├── api/errors.ts         ApiError
│   ├── api/resource.ts       fábrica de chamadas CRUD (resourceApi)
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

## Telas de cadastro

Unidades, usuários, categorias, fornecedores e ingredientes seguem o mesmo contrato na API (lista paginada com `search` e `active`, criar, editar, desativar e reativar). Por isso as partes repetidas foram extraídas:

| Peça | Onde | Faz |
| --- | --- | --- |
| `resourceApi(path)` | `lib/api/resource.ts` | Gera `list`, `get`, `create`, `update`, `deactivate`, `activate` para um caminho |
| `useResourceList`, `useSaveResource`, `useToggleActive` | `components/resource/hooks.ts` | Hooks do TanStack Query; salvar ou desativar invalida o cache do recurso |
| `useListState` | `components/resource/hooks.ts` | Busca com espera de 300 ms, "mostrar inativos" e página |
| `ListToolbar`, `ResourceTable`, `Pagination`, `RowActions` | `components/resource/` | Barra de busca, tabela com situação e ações, paginação |
| `FormDialog`, `TextField` | `components/resource/` | Janela do formulário e campo de texto com rótulo e erro |
| `showApiError` | `components/resource/form-errors.ts` | Põe o erro do backend embaixo do campo certo, pelo `code` |

Uma feature nova de cadastro precisa só de: `api.ts` (tipos gerados + `resourceApi`), `schemas.ts` (zod), o formulário e a página, que descreve as colunas.

**Tipos sem escrever à mão:** `resourceApi<Unit, UnitInput, UnitPage>("/units")` recebe os três tipos gerados do OpenAPI (`Schema<"UnitResponse">` etc.).

**Permissões na tela:** `features/auth/permissions.ts` diz o que cada perfil vê (`can.editCatalog(role)`). Esconde botões e links; quem barra de verdade é o backend.

**Seletores nativos:** `NativeSelect` usa o `<select>` do navegador, acessível e compatível com o react-hook-form sem adaptação.

## Telas de estoque e compras

Estoque, movimentações e compras não são cadastros (não têm desativar), então usam as tabelas do shadcn direto, com estas peças a mais:

| Peça | Onde | Faz |
| --- | --- | --- |
| `useSelectedUnit`, `UnitSelect` | `features/units/` | Unidade escolhida no topo da tela; lembra a última no `sessionStorage` |
| `QuantityFields` | `features/stock/components/` | Quantidade + medida, só com medidas da mesma grandeza do ingrediente |
| `StockActionDialog` | `features/stock/components/` | Os formulários de mínimo, perda, ajuste e transferência de uma linha |
| `useStockMutation` | `features/stock/hooks.ts` | Toda operação de estoque invalida as telas de estoque e de histórico |
| `ConfirmDialog` | `components/resource/` | Confirmação antes de receber ou cancelar uma compra |
| `parseDecimal`, `parseMoneyToCents`, `formatQuantity`, `formatMoney` | `lib/format.ts` | Números em pt-BR nos dois sentidos |

**Números digitados:** os campos de quantidade e de valor são texto, para aceitar vírgula ("1,5", "112,50"). Viram número só no envio. Dinheiro vai em centavos inteiros: `Math.round(12.9 * 100)`, porque `12.9 * 100` em JavaScript dá `1290.0000000000002`.

**Itens da compra:** `useFieldArray` do react-hook-form controla a lista dinâmica de itens. O total aparece somando os campos com `form.watch("items")`.

## Telas de cardápio e pedidos

| Peça | Onde | Faz |
| --- | --- | --- |
| `ProductFormDialog` + `VariantFields` | `features/menu/components/` | Produto com variações, e a ficha técnica dentro de cada variação |
| `useMenuOptions` | `features/orders/hooks.ts` | O cardápio ativo como lista plana ("Margherita G") para o seletor do pedido |
| `useOrderMutation` | `features/orders/hooks.ts` | Toda mudança de pedido invalida pedidos, estoque e histórico (preparar e cancelar mexem no estoque) |
| `CancelOrderDialog` | `features/orders/components/` | Motivo e destino dos ingredientes (voltam ou descartados) no cancelamento em preparo |
| `shortId` | `lib/format.ts` | Código curto do pedido (8 primeiros caracteres do id), o mesmo nas telas de pedidos e de movimentações |

**Lista dentro de lista:** cada `useFieldArray` controla uma lista. O produto tem uma lista de variações, e cada variação tem a sua lista de ingredientes. Por isso a variação é um componente próprio (`VariantFields`), que chama o seu `useFieldArray` com o caminho `variants.${index}.recipe`. Um hook não pode ser chamado dentro de um `map`, mas pode em cada componente que o `map` renderiza.

**Regra que depende do estado:** no cancelamento, o motivo é obrigatório só em preparo. O schema recebe um campo `inPreparation` que não vai para a API, e o `refine` usa esse campo. O backend confere de novo.

**`FormDialog`** ganhou `submitLabel` e `closeLabel`: no cancelamento, os botões são "Cancelar pedido" e "Voltar", para não haver dois botões "Cancelar" com sentidos opostos.

## Telas de alertas, previsão, relatórios e auditoria

| Peça | Onde | Faz |
| --- | --- | --- |
| `StockAlertsPanel` | `features/alerts/components/` | Painel do Início com os alertas de estoque das unidades da pessoa |
| contador no menu | `components/app-nav.tsx` | Número de alertas ao lado de "Estoque" (`useStockAlertSummary`) |
| `ReportsPage` + `report-tables.tsx` | `features/reports/components/` | Abas de consumo, perdas e vendas; só a aba aberta é buscada |
| `AuditPage` + `format.ts` | `features/audit/` | Lista da auditoria e a conversão de cada valor em texto |
| `ForecastPage` | `features/forecast/` | Previsão agrupada por fornecedor; `groupBySupplier` e `toPurchaseDraft` ficam em `api.ts`, sem React, fáceis de testar |
| `NotificationSettings` | `features/account/components/` | Liga e desliga o resumo por e-mail; salva ao clicar |
| `PeriodFields` | `components/resource/period-fields.tsx` | Dois campos de data (de / até), usados nos relatórios, na auditoria e nas movimentações |
| `period.ts` | `lib/period.ts` | "Hoje" no fuso de São Paulo, últimos 30 dias, meia-noite com `-03:00` |

**Atualizar sem invalidar:** os alertas dependem do saldo, que muda com compras, pedidos e perdas. Em vez de cada mutação lembrar de invalidar os alertas, a consulta é refeita a cada troca de tela e a cada minuto (`refetchInterval`). Para um painel, é simples e suficiente.

**"Hoje" não é o do navegador:** às 22h do dia 21 em São Paulo já é dia 22 em UTC. O `period.ts` usa `Intl.DateTimeFormat` com `timeZone: "America/Sao_Paulo"` para saber o dia da pizzaria.

## Formulários

`react-hook-form` controla os campos; `zod` define as regras (`schemas.ts`); `zodResolver` liga os dois. O tipo do formulário sai do schema (`z.infer<typeof loginSchema>`), então regra e tipo nunca ficam diferentes.

Os componentes `Form`, `FormField`, `FormItem`, `FormLabel`, `FormControl` e `FormMessage` (shadcn) ligam cada campo ao seu rótulo e à mensagem de erro, com acessibilidade certa.

## Estilo

Tailwind 4 com as variáveis de cor do shadcn em `app/globals.css`. Componentes novos do shadcn são adicionados com `npx shadcn add <nome>` e ficam em `components/ui/`, editáveis.

## Lint e formatação

Biome faz as duas coisas (`npm run lint`, `npm run format`). A configuração está em `biome.json`.
