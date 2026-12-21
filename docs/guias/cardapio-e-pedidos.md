# Cardápio, pedidos e baixa automática

Como o Easy Inventory sabe o que cada pizza gasta, como um pedido tira isso do estoque e como o cancelamento devolve. Módulos `menu` e `orders` (F3), mais o que mudou no `stock`. As regras de negócio estão em [`dominio.md`](../dominio.md#cardápio-e-pedidos-f3); as decisões, no [ADR 008](../adr/008-produto-com-variacoes.md) e no [ADR 013](../adr/013-baixa-e-estorno-de-pedidos.md).

## As tabelas

| Tabela | Uma linha é | Muda? |
| --- | --- | --- |
| `products` | Um item do cardápio (Margherita) | Nome e descrição; desativa em vez de apagar |
| `product_variants` | Uma versão vendável (Margherita G), com preço | Preço e ficha; **nunca é apagada** (pedidos apontam para ela) |
| `recipe_items` | Quanto de um ingrediente a variação gasta | À vontade: a baixa grava o que consumiu |
| `orders` / `order_items` | Um pedido e os itens, com o preço do momento | Itens só enquanto `PENDING` |

## Cardápio: o produto é salvo inteiro

O formulário mostra o produto com as variações e a ficha de cada uma, e o `PUT /api/products/{id}` recebe tudo de uma vez. As regras valem para o conjunto: pelo menos uma variação, cada uma com preço e pelo menos um ingrediente, sem variação nem ingrediente repetido.

**Variação identificada pelo nome.** O corpo não tem id de variação. O `Product.replaceVariants` compara pelo nome, sem diferenciar maiúsculas:

```text
já existe "G"  → atualiza preço e ficha (e reativa, se estava fora do cardápio)
"GG" é novo    → cria
"P" sumiu      → desativa (pedidos antigos continuam apontando para ela)
```

Por que não pelo id: tirar o "G" e depois pôr de novo reaproveita a mesma linha, então nunca existem duas linhas "G" no mesmo produto e o índice único `(product_id, lower(name))` não bate. Renomear "Grande" para "G" vira desativar uma e criar a outra; os pedidos antigos continuam mostrando "Grande".

**Ficha na medida base.** A pessoa digita "250 g" ou "0,25 kg"; o `IngredientSummary.toBase()` converte e o banco guarda 250 (g), como no estoque. Na baixa não há conversão nenhuma.

**Para o módulo orders**, o `ProductService.variants(ids)` entrega `VariantSummary` (nomes, preço, `forSale` e a ficha), sem expor a entidade, como o `IngredientSummary` faz para o estoque.

## O ciclo do pedido

```text
PENDING ──start──> IN_PREPARATION ──complete──> COMPLETED
   │                     │
   └──cancel──> CANCELED <──cancel──┘
```

| Rota | De → para | Estoque |
| --- | --- | --- |
| `POST /api/orders` | → `PENDING` | nada |
| `PUT /api/orders/{id}` | `PENDING` | nada |
| `POST /api/orders/{id}/start` | `PENDING` → `IN_PREPARATION` | **baixa** (`ORDER_CONSUMPTION`) |
| `POST /api/orders/{id}/complete` | `IN_PREPARATION` → `COMPLETED` | nada |
| `POST /api/orders/{id}/cancel` | `PENDING` → `CANCELED` | nada |
| `POST /api/orders/{id}/cancel` | `IN_PREPARATION` → `CANCELED` | **estorno** (`ORDER_REVERSAL`, e `WASTE` se `DISCARD`) |

Qualquer outra passagem responde `422 INVALID_ORDER_STATUS`. A regra mora na entidade (`Order.start`, `Order.cancel`...), com cláusulas de guarda (`requireStatus`) em vez de `if/else`.

**Os três perfis usam todas as rotas**, nas unidades em que trabalham. Pedido de outra unidade responde 404.

**Preço do momento.** O item copia o preço da variação quando entra no pedido (`unit_price_cents`). Subir o preço amanhã não muda o pedido de hoje. Ao editar, item que continua mantém o preço com que entrou; só a quantidade muda.

## A baixa (`start`)

```java
Order order = lockForChange(user, id);      // 1. trava o pedido (FOR UPDATE)
order.start(user.id());                     // 2. PENDING → IN_PREPARATION
stockService.consumeForOrder(unit, order, user, consumptionOf(order)); // 3. baixa
```

`consumptionOf` multiplica a ficha de cada variação pela quantidade e **soma por ingrediente**: duas Margheritas e uma Calabresa viram um movimento de farinha só. Isso deixa o histórico limpo e trava cada saldo uma vez.

Tudo na mesma transação. O `consumeForOrder` tem `Propagation.MANDATORY` (como o recebimento de compra): o Spring recusa chamá-lo fora de uma transação aberta.

**Dois cliques em "Preparar".** Sem o lock no pedido, os dois leriam `PENDING` e dariam baixa em dobro. Com `findForUpdate`, o segundo espera, vê `IN_PREPARATION` e recebe `INVALID_ORDER_STATUS`. O `OrderConcurrencyTest` prova isso com 8 threads.

**Ordem dos locks:** sempre o pedido primeiro, depois os saldos em ordem de ingrediente (a mesma regra do [ADR 012](../adr/012-saldo-com-lock-e-movimentos.md)). Oito pedidos com farinha e mussarela preparados juntos não fazem deadlock; o mesmo teste prova isso.

## Saldo negativo

O consumo usa `StockBalance.applyAllowingNegative`. As outras operações usam `apply`, que agora tem duas regras:

| Operação | Pode deixar negativo? |
| --- | --- |
| Baixa, estorno e descarte de pedido | Sim (`applyAllowingNegative`) |
| Saída manual: perda, ajuste para menos, transferência | Não: `INSUFFICIENT_STOCK` |
| Entrada: compra, transferência recebida | Sempre passa, mesmo se o saldo continuar negativo |

Por que a entrada sempre passa: se um pedido deixou −3 kg e chegou uma compra de 2 kg, recusar a compra só pioraria o inventário.

O `StockItemResponse` traz `needsAdjustment: true` quando o saldo está negativo, e a tela de estoque mostra "Precisa de ajuste". A correção é contar o estoque e registrar um ajuste (que recebe a contagem, então o saldo fica certo de uma vez).

## O estorno (`cancel` em preparo)

```java
movementRepository.findByOrderIdAndType(orderId, ORDER_CONSUMPTION)  // o que saiu de verdade
    → para cada ingrediente: ORDER_REVERSAL (+ o que saiu)
    → se DISCARD: logo em seguida WASTE (− o mesmo)
```

- **Devolve o que foi baixado, não o que a ficha diz hoje.** Se a ficha passou de 300 g para 500 g depois do preparo, o estorno devolve 300 g. O `estornoDevolveOQueFoiBaixadoMesmoQueAFichaTenhaMudado` prova isso.
- **Nada é editado.** Uma flag na baixa original (`reversed_at`) faria o saldo subir num momento que não aparece no histórico. Com o movimento inverso, cada linha tem o seu `balance_after` certo e o saldo continua sendo a soma dos movimentos.
- **`DISCARD` não mexe no saldo** (+300 e −300), mas reclassifica: no relatório de desperdício aquilo aparece como perda, e não como pizza vendida.
- O motivo do cancelamento vai em `cancel_reason` do pedido e no `reason` de cada movimento.

## Barreiras no banco (migração V4)

- `orders_*_ck`: pedido em preparo sempre tem quem começou; fechado sempre tem quem fechou; cancelado no preparo sempre tem motivo e destino.
- `stock_movements_sign_ck`: `ORDER_REVERSAL` só entra.
- `stock_movements_order_ck`: baixa e estorno sempre apontam para um pedido; fora eles, só o `WASTE` de um pedido descartado pode apontar.
- `stock_balances_quantity_ck` **saiu**: o saldo pode ficar negativo pelo consumo.

## Na tela

- **Cardápio** (`/cardapio`): todos consultam; admin e gerente editam. O formulário tem duas listas dinâmicas, uma dentro da outra (veja [frontend-estrutura.md](frontend-estrutura.md#telas-de-cardápio-e-pedidos)).
- **Pedidos** (`/pedidos`): todos os perfis. Botões por situação: editar, preparar (com confirmação, porque mexe no estoque), concluir e cancelar. Cancelar em preparo pede motivo e o destino dos ingredientes.
- **Estoque**: selo "Precisa de ajuste" no saldo negativo.
- **Movimentações**: "Estorno de pedido" e o código do pedido no detalhe.
