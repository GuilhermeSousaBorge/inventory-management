# Estoque, movimentações e compras

Como o Easy Inventory guarda quanto há de cada ingrediente em cada loja, como esse número muda e por que ele nunca fica errado quando várias pessoas mexem ao mesmo tempo. Módulos `stock` e `purchases` (F2). A baixa e o estorno dos pedidos (F3) estão em [cardapio-e-pedidos.md](cardapio-e-pedidos.md). As regras de negócio estão em [`dominio.md`](../dominio.md#estoque-movimentações-e-compras-f2); a decisão técnica, no [ADR 012](../adr/012-saldo-com-lock-e-movimentos.md).

## As tabelas

| Tabela | Uma linha é | Muda? |
| --- | --- | --- |
| `stock_balances` | O saldo e o mínimo de um ingrediente numa unidade | Sim, a cada movimento |
| `stock_movements` | Uma entrada ou saída, com quem, quando e por quê | Nunca: só insere |
| `purchases` / `purchase_items` | Uma compra e os itens dela | Só enquanto `PENDING` |

O saldo poderia ser calculado somando os movimentos, mas isso fica mais lento a cada dia. Então ele é gravado (`stock_balances`) e o histórico fica ao lado (`stock_movements`). As duas tabelas sempre mudam juntas, na mesma transação, e só o `StockService` mexe nelas.

Cada movimento guarda `quantity` com sinal (+ entra, − sai) e `balance_after` (como ficou o saldo). Assim o histórico mostra a evolução sem recalcular, e um relatório de perdas é só um `SUM`.

## Medida base

O banco guarda tudo na medida base da grandeza: g, ml ou un ([ADR 011](../adr/011-medidas-e-quantidades.md)). 25 kg viram `25000.000`.

```text
tela: "2,5" + "KG"  →  QuantityRequest(2.5, KG)  →  IngredientSummary.toBase()  →  2500 (g)  →  banco
banco: 2500 (g)  →  IngredientSummary.fromBase()  →  2.5  →  resposta com measureUnit "KG"  →  tela: "2,5 kg"
```

- A pessoa pode digitar em qualquer medida da mesma grandeza (pesou em g um ingrediente controlado em kg). Outra grandeza dá `INCOMPATIBLE_UNITS`.
- As respostas trazem sempre os números já na medida do ingrediente, mais o campo `measureUnit`.
- Quem converte é o `IngredientSummary`, que o catálogo entrega aos outros módulos no lugar da entidade.

## O roteiro de toda mudança de saldo

```java
unitService.requireAccess(user, unitId);              // 1. unidade no alcance e ativa
IngredientSummary ingredient = ingredientService.require(id);
BigDecimal amount = positiveInBase(ingredient, qty);   // 2. converte para a base
StockBalance balance = lockOrCreate(unitId, id);       // 3. trava a linha do saldo
BalanceChange change = withdraw(balance, amount, ...); //    aplica (recusa se ficar negativo)
movementRepository.save(StockMovement.loss(change, type, reason)); // 4. grava o movimento
```

Tudo dentro de um `@Transactional`: se o passo 4 falha, o passo 3 é desfeito.

## Por que o lock (o problema do "ler e depois gravar")

Sem cuidado, duas perdas de 1 kg ao mesmo tempo, com 1 kg no estoque:

```text
Requisição A: lê saldo = 1     Requisição B: lê saldo = 1
Requisição A: 1 - 1 = 0, ok    Requisição B: 1 - 1 = 0, ok
Requisição A: grava 0          Requisição B: grava 0      → saíram 2 kg de 1 kg
```

Com o lock pessimista (`@Lock(PESSIMISTIC_WRITE)`, que vira `SELECT ... FOR UPDATE`), a requisição B espera na leitura até A terminar, e então lê 0 e recusa com `INSUFFICIENT_STOCK`. O `StockConcurrencyTest` prova isso com 8 threads.

**Por que não lock otimista (`@Version`):** ele deixa as duas lerem e recusa a segunda na hora de gravar. Aí a segunda precisaria tentar de novo. Saídas simultâneas do mesmo item vão ser comuns na F3 (vários pedidos de pizza ao mesmo tempo), então esperar a vez é melhor do que errar e repetir.

### A linha que ainda não existe

`SELECT ... FOR UPDATE` só trava linha que existe. Na primeira movimentação de um ingrediente numa unidade, a linha ainda não está lá. Por isso `lockOrCreate` faz dois passos:

1. `INSERT ... ON CONFLICT (unit_id, ingredient_id) DO NOTHING`: cria se não existir. Se duas requisições chegarem juntas, o Postgres garante que só uma cria; a outra não faz nada (e não dá erro).
2. `SELECT ... FOR UPDATE`: agora a linha existe, e as duas disputam o lock normalmente.

### Deadlock e a ordem dos locks

Uma transferência trava dois saldos: o da origem e o do destino. Imagine A→B e B→A ao mesmo tempo:

```text
Transferência 1: trava A, quer B    Transferência 2: trava B, quer A    → cada uma espera a outra para sempre
```

Isso é um deadlock. O Postgres percebe e derruba uma delas com erro. A solução é todo mundo travar na mesma ordem: o `StockService` ordena por id da unidade (`LOCK_ORDER`) antes de travar. As duas transferências querem A primeiro; a segunda espera a primeira terminar e segue. O recebimento de compra, que trava vários ingredientes da mesma unidade, ordena por id do ingrediente: a ordem geral é sempre (unidade, ingrediente).

### Barreiras no banco

Mesmo com as regras no Java, o banco confere de novo:

- ~~`stock_balances_quantity_ck`: saldo nunca negativo.~~ Saiu na F3 (migração V4): o consumo por pedido pode deixar o saldo negativo ([ADR 013](../adr/013-baixa-e-estorno-de-pedidos.md)). As saídas manuais continuam barradas pelo `StockBalance.apply`.
- `stock_movements_sign_ck`: compra e estorno de pedido só entram, perda e consumo só saem, ajuste pode ir dos dois jeitos.
- `stock_movements_order_ck` (F3): baixa e estorno sempre apontam para o pedido.
- `stock_movements_adjustment_reason_ck`: ajuste sempre com motivo.
- `stock_movements_transfer_ck` e `..._purchase_ck`: transferência sempre aponta para a outra loja, compra sempre para a compra.

Se um bug no service deixar passar, a transação falha em vez de gravar dado errado.

## Movimentos

| Rota | Tipo gravado | Quem | Observação |
| --- | --- | --- | --- |
| `POST /api/units/{id}/movements/losses` | `WASTE` ou `SPOILAGE` | admin, gerente | Motivo opcional |
| `POST /api/units/{id}/movements/adjustments` | `ADJUSTMENT` (+ ou −) | admin, gerente | Recebe a **contagem**; motivo obrigatório |
| `POST /api/units/{id}/movements/transfers` | `TRANSFER_OUT` + `TRANSFER_IN` | admin, gerente | Destino: qualquer unidade ativa |
| `POST /api/purchases/{id}/receive` | `PURCHASE` (um por item) | admin, gerente | Veja "Compras" |
| `GET /api/units/{id}/movements` | | todos | Filtros `ingredientId`, `type`, `from`, `to` |

Cada tipo tem um método de fábrica na entidade (`StockMovement.loss`, `.adjustment`, `.transfer`, `.purchase`) com só os campos que fazem sentido para ele. Não há rota para editar ou apagar: movimento errado se corrige com um ajuste.

**Ajuste por contagem:** a pessoa diz "contei 9,5 kg". O `StockBalance.differenceTo(counted)` calcula a diferença para o saldo (−0,5 kg) e é isso que vira o movimento. Contar é o que ela fez de fato; fazer a conta de cabeça é onde o erro entra.

**Transferência:** os dois movimentos têm o mesmo `transferId`, e cada um aponta para a outra loja (`counterpartUnit`). O gerente pode mandar para uma loja em que não trabalha; para isso existe `GET /api/units/transfer-destinations`, que lista id e nome de todas as unidades ativas (só para admin e gerente). Essa rota revela o nome das outras lojas ao gerente, o que é consequência da decisão de permitir enviar para elas.

**Período no histórico:** com data nula, o driver do Postgres não sabe o tipo do parâmetro em `(:from is null or ...)` e a consulta falha. Por isso o service troca "sem data" por datas extremas antes de consultar.

## Estoque mínimo e lista de reposição

`PUT /api/units/{unitId}/stock/{ingredientId}/minimum` com `{ "minimum": { "amount": 5, "unit": "KG" } }`, ou `{ "minimum": null }` para tirar.

`GET /api/units/{unitId}/stock?belowMinimum=true` lista só o que está **abaixo** (estritamente menor) do mínimo. Com mínimo 5 kg e saldo 5 kg, ainda não falta.

A lista de estoque faz `LEFT JOIN` de `ingredients` com `stock_balances`: um ingrediente recém-cadastrado aparece com saldo zero, sem precisar criar a linha antes. Ingrediente desativado só aparece se ainda tiver saldo.

## Compras

```text
POST /api/purchases           → PENDING   (pode editar: PUT /api/purchases/{id})
POST /api/purchases/{id}/receive → RECEIVED (entrada no estoque de todos os itens)
POST /api/purchases/{id}/cancel  → CANCELED (nada entra)
```

- **Status só anda para a frente.** `Purchase.requirePending()` barra qualquer mudança depois de recebida ou cancelada (`PURCHASE_NOT_PENDING`).
- **Receber duas vezes:** dois cliques em "Receber" ao mesmo tempo poderiam ler `PENDING` os dois e dar entrada em dobro. O `PurchaseService` trava a compra (`findForUpdate`) antes de mudar; o segundo clique espera e então vê `RECEIVED`.
- **Mesma transação:** `PurchaseService.receive` muda o status e chama `StockService.receivePurchase`, marcado com `Propagation.MANDATORY`: o Spring recusa chamá-lo fora de uma transação aberta. Se a entrada de um item falhar, a compra continua pendente.
- **Editar itens:** os itens são atualizados no lugar, e não apagados e recriados. O Hibernate executa os `INSERT` antes dos `DELETE` no flush; apagar e recriar o mesmo ingrediente bateria no índice único `(purchase_id, ingredient_id)`.
- **Compra vinda da previsão:** a tela de Previsão abre o mesmo formulário já preenchido ([previsao-e-avisos.md](previsao-e-avisos.md#na-tela)). Para o backend é uma compra comum.
- **Preço:** cada item tem o **total do item em centavos** (`Money`), o número que está na nota. Preço por kg, se um relatório precisar, é total ÷ quantidade.

## Dinheiro: `Money`

`Money` é um `record` com `long cents`, nunca negativo. R$ 12,90 é `1290`.

- Inteiro em vez de `BigDecimal` em reais: dinheiro tem só 2 casas, e somar inteiros é exato.
- `plus()` usa `Math.addExact`, que dá erro em vez de virar um número negativo se estourar.
- No banco, `BIGINT` (coluna `total_cents`), pelo `MoneyConverter`.
- No front, `parseMoneyToCents("12,90")` usa `Math.round`, porque `12.9 * 100` em JavaScript dá `1290.0000000000002`.

## Módulos sem depender de entidades alheias

`StockBalance`, `StockMovement`, `Purchase` e `PurchaseItem` guardam só ids (`unitId`, `ingredientId`, `supplierId`, `createdBy`), como o `User` guarda as unidades. Os nomes chegam em lote:

```java
Names names = new Names(
        ingredientService.summaries(ingredientIds),
        userService.summaries(userIds),
        unitService.summaries(unitIds));
```

Uma consulta por tipo de nome para a página inteira, em vez de três por linha (o problema "N+1"). Nos itens da compra, `@BatchSize(size = 100)` faz o mesmo: os itens de todas as compras da página vêm numa consulta só.

## Na tela

- **Estoque** (`/estoque`): unidade, busca, categoria e "Só abaixo do mínimo". Admin e gerente têm, em cada linha, os botões de mínimo, perda, ajuste e transferência.
- **Movimentações** (`/movimentacoes`): histórico da unidade, filtro por tipo, quantidade em verde (entrada) ou vermelho (saída).
- **Compras** (`/compras`, só admin e gerente): lista com filtros; nova compra com itens dinâmicos; receber e cancelar pedem confirmação.

Os detalhes das peças do front estão em [frontend-estrutura.md](frontend-estrutura.md#telas-de-estoque-e-compras).
