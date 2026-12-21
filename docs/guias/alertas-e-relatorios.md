# Alertas e relatórios

Como o Easy Inventory avisa que um ingrediente está acabando e como monta os relatórios de consumo, perdas e vendas. Módulos `alerts` e `reports` (F4). As regras de negócio estão em [`dominio.md`](../dominio.md#alertas-relatórios-e-auditoria-f4); a decisão técnica, no [ADR 014](../adr/014-auditoria-por-eventos-e-relatorios-calculados.md).

## Nada é guardado

Nem o alerta nem o relatório têm tabela. Os dois são **consultas** sobre o que já existe:

| O quê | Lê | Calcula |
| --- | --- | --- |
| Alerta de estoque | `stock_balances` | saldo negativo, ou saldo abaixo do mínimo |
| Consumo | `stock_movements` (`ORDER_CONSUMPTION`, `ORDER_REVERSAL`) | baixas menos estornos, por ingrediente |
| Perdas | `stock_movements` (`WASTE`, `SPOILAGE`) | soma de cada tipo, por ingrediente |
| Vendas | `orders`, `order_items` (concluídos) | pedidos, faturamento, ticket médio, ranking |
| Custo | `purchases`, `purchase_items` (recebidas) | custo médio ponderado |

Guardar uma cópia (uma tabela `alerts` com "lido/resolvido", ou um resumo diário de vendas) obrigaria a manter as duas coisas em sincronia a cada movimento. Um alerta "resolvido" com o saldo ainda baixo seria mentira. Calcular na hora é sempre certo; o preço é um pouco de trabalho do banco a cada consulta, que os índices resolvem.

## Alerta de estoque

```text
GET /api/alerts/stock          lista paginada, negativos primeiro, depois por nome
GET /api/alerts/stock/summary  { belowMinimum, needsAdjustment, total }
```

- **Quem vê:** todos os perfis, nas suas unidades ativas (`UnitService.activeIdsVisibleTo`). O atendente também precisa saber que a mussarela acabou. `?unitId=` filtra uma unidade; fora do alcance, 404.
- **Negativo** (`NEEDS_ADJUSTMENT`) entra sempre, mesmo com o ingrediente desativado: alguém precisa contar.
- **Abaixo do mínimo** (`BELOW_MINIMUM`) só para ingrediente ativo e com mínimo definido. Saldo negativo conta só como negativo, para não contar duas vezes.
- A consulta (`StockBalanceRepository.findAlerts`) faz um `JOIN` de leitura com `ingredients` para ordenar por nome e paginar no banco, como a tela de estoque.

Quem decide **quais unidades** é o módulo `alerts`; quem lê os saldos é o `StockService`. Assim continua valendo a regra "só o módulo `stock` lê `stock_balances`".

O mesmo `AlertService` alimenta o resumo diário por e-mail ([previsao-e-avisos.md](previsao-e-avisos.md#resumo-diário-do-estoque)).

No frontend, o painel fica no Início (`StockAlertsPanel`) e o menu mostra um contador vermelho ao lado de "Estoque". Os dois refazem a consulta a cada minuto e a cada troca de tela, em vez de cada ação do estoque lembrar de avisar o painel.

## Relatórios

```text
GET /api/reports/consumption?unitId=&from=2026-12-01&to=2026-12-31
GET /api/reports/losses?...
GET /api/reports/sales?...
```

Só admin e gerente (`@PreAuthorize`, o atendente recebe 403). Sem `unitId`, soma todas as unidades que a pessoa enxerga (o admin inclui as desativadas, para consultar o histórico delas).

### Como um relatório é montado

```text
ReportService.consumption
  ├─ DateRange.of(from, to, clock)            período em dias → instantes no fuso da pizzaria
  ├─ scope(user, unitId)                      quais unidades (UnitService)
  ├─ StockService.totals(units, tipos, ...)   o banco soma: uma linha por ingrediente e tipo
  ├─ IngredientService.summaries(ids)         nomes e medidas
  ├─ PurchaseService.averageCosts(ids, fim)   custo médio de cada ingrediente
  └─ junta, converte para a medida do ingrediente, calcula o custo e ordena
```

O banco faz a parte pesada (`SUM ... GROUP BY`), e só as somas viajam para o Java. Somar no Java exigiria trazer cada movimento do período, o que fica lento com meses de pedidos.

Consultas de soma usam **SQL nativo** quando somam um campo que na entidade é `Money` (com conversor): o JPQL não soma um tipo convertido. O resultado vem numa **projeção por interface** (`PurchaseRepository.CostTotals`): o Spring Data cria um objeto que responde `getTotalCents()` a partir da coluna `totalCents`.

### Consumo e perdas

- Consumo = −(baixas + estornos), porque as saídas estão gravadas negativas. Pedido cancelado em preparo com `RETURN` zera; ingrediente que zerou sai da lista.
- Pedido cancelado com `DISCARD` grava estorno + desperdício (ADR 013), então sai do consumo e aparece nas perdas.
- Perdas mostram desperdício e descarte por validade em colunas separadas, porque pedem ações diferentes.

### Custo médio ponderado

```text
compras recebidas de farinha: 10 kg por R$ 300 e 1 kg por R$ 50
custo médio = (30000 + 5000) centavos / 11000 g
custo de 600 g = 35000 × 600 / 11000 = 1909,09 → R$ 19,09
```

- "Ponderado": compra grande pesa mais. A média simples dos preços por quilo daria R$ 40.
- O `AverageCost` guarda os **dois totais** e divide uma vez só, no fim, arredondando ao centavo (`HALF_UP`). Dividir primeiro e multiplicar depois acumularia erro de arredondamento.
- Só compras recebidas **até o fim do período** e de **todas as unidades** (o catálogo é único; a transferência não leva custo).
- Ingrediente nunca comprado fica com custo `null` (na tela, "—"), e o relatório traz `missingCost: true`. Um zero pareceria "de graça".

### Vendas

- Pedidos `COMPLETED` cuja **data de conclusão** (`closed_at`) cai no período. Cancelado não entra.
- Valor = quantidade × preço guardado no item (o preço do momento da venda), nunca o do cardápio de hoje.
- Ticket médio = faturamento ÷ pedidos, arredondado ao centavo.
- O índice parcial `orders_completed_idx ... WHERE status = 'COMPLETED'` (V5) só contém os concluídos: fica menor que um índice da tabela toda e é exatamente o que o relatório lê.

### Por que sem paginação

Cada relatório tem no máximo uma linha por ingrediente ou por variação do cardápio, e os totais do topo precisam da lista inteira. É a segunda exceção à regra de listas paginadas, depois de `GET /api/measure-units`.

## Período e fuso

O banco guarda instantes (`timestamptz`), sem fuso. Mas "o dia 21" da pizzaria começa à meia-noite de São Paulo, que é 03h em UTC. O `DateRange` resolve isso:

```java
DateRange period = DateRange.of(from, to, clock);   // 2026-12-01 a 2026-12-31
period.start();  // 2026-12-01T00:00-03:00 (inclusive)
period.end();    // 2027-01-01T00:00-03:00 (exclusive): o último dia entra inteiro
```

- O fuso vem de `app.time-zone` (padrão `America/Sao_Paulo`), num `Clock` do Spring (`TimeConfig`). Assim "hoje" é o de São Paulo, e um teste pode trocar o relógio.
- Sem datas: os últimos 30 dias até hoje. Início depois do fim, ou mais de 366 dias: 400 `INVALID_PERIOD`.
- No frontend, `src/lib/period.ts` calcula "hoje" no fuso de São Paulo (às 22h do dia 21 já é dia 22 em UTC) e o `PeriodFields` mostra os dois campos de data. A tela de Movimentações usa o mesmo filtro, convertendo o dia para a meia-noite com `-03:00`.

## Testes

- `AlertControllerTest`: negativo primeiro, contador, escopo por unidade (404), alerta some quando o saldo volta, ingrediente desativado.
- `ReportControllerTest`: consumo com estorno e custo médio, perdas com pedido descartado, vendas só concluídas, unidade alheia (404), atendente (403), período inválido.
- `DateRangeTest` e `AverageCostTest`: as regras de período e de arredondamento, sem banco.
