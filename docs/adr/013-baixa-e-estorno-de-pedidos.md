# 013. Baixa no preparo, estorno por movimento inverso e saldo negativo pelo consumo

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
Na F3 o pedido passa a tirar ingredientes do estoque pela ficha técnica. Guilherme decidiu que a baixa acontece quando o pedido entra em preparo e que, se o pedido for cancelado depois disso, os ingredientes voltam. Faltava decidir como registrar a volta e o que fazer quando o consumo pede mais do que o saldo do sistema.

Opções avaliadas para registrar a volta:

| Opção | Prós | Contras |
| --- | --- | --- |
| **A. Movimento inverso `ORDER_REVERSAL`** | Histórico só recebe linhas; saldo continua batendo com a soma dos movimentos; `balance_after` continua certo; relatório mostra cancelamentos | Consumo líquido = baixas − estornos; mais linhas |
| B. Flag na baixa original (`reversed_at`) | Uma linha por ingrediente | Edita um movimento; o saldo sobe num momento que o histórico não mostra; soma deixa de bater com o saldo |
| C. Apagar as baixas | Simples | Perde auditoria; `balance_after` das linhas seguintes fica errado |
| D. `ADJUSTMENT` com motivo | Sem tipo novo | Mistura cancelamento com erro de inventário; sem ligação estruturada com o pedido |
| E. `ORDER_CONSUMPTION` positivo | `SUM` por tipo dá o líquido | Um tipo com dois sentidos; afrouxa o check de sinal |

Opções para o consumo maior que o saldo: (a) recusar o preparo, (b) aceitar saldo negativo e sinalizar, (c) baixar só o que há.

## Decisão
Guilherme aprovou as recomendações em 2026-12-21:

- **Estorno por movimento inverso (A).** Cancelar um pedido em preparo grava um `ORDER_REVERSAL` (entrada) por ingrediente, com `order_id`. O estorno devolve **exatamente o que foi baixado**, lido dos movimentos do pedido, e não recalcula pela ficha atual.
- **Quem cancela escolhe o destino dos ingredientes:** `RETURN` (padrão, voltam ao estoque) ou `DISCARD` (a pizza já estava montada). `DISCARD` grava o `ORDER_REVERSAL` e logo um `WASTE` do mesmo tamanho, ambos ligados ao pedido: o saldo fica como estava e os relatórios contam aquilo como desperdício. Motivo obrigatório.
- **Consumo por pedido aceita saldo negativo (b).** O saldo negativo aparece na tela de estoque como "Precisa de ajuste". Saídas manuais (perda, ajuste, transferência) continuam barradas com `INSUFFICIENT_STOCK`, e entradas sempre passam, mesmo que o saldo continue negativo.
- A baixa é feita **um movimento por ingrediente por pedido** (somando os itens), na mesma transação que muda o status, travando o pedido e depois os saldos em ordem de ingrediente (ADR 012).

## Consequências
- O histórico continua imutável e o saldo continua sendo a soma dos movimentos.
- Relatórios de consumo (F4) somam `ORDER_CONSUMPTION` e `ORDER_REVERSAL` do período; desperdício inclui os `WASTE` com `order_id`.
- A barreira `CHECK (quantity >= 0)` do saldo saiu do banco (migração V4). Quem garante as saídas manuais é só o Java (`StockBalance.apply`). Em troca, `stock_movements_order_ck` garante que baixa e estorno sempre apontam para um pedido.
- Mudar a ficha técnica nunca altera pedidos que já foram para o preparo.
- A venda nunca trava por erro de inventário; em compensação, um saldo negativo pede que alguém conte o estoque.
