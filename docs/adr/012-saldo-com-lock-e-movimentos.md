# 012. Saldo gravado com lock pessimista, ao lado dos movimentos

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
O saldo de um ingrediente numa unidade muda o tempo todo e por várias pessoas ao mesmo tempo (recebimento de compra, perda, transferência e, na F3, cada pedido). Duas saídas simultâneas que leem o mesmo saldo podem passar as duas e deixar o estoque negativo. Também precisamos do histórico completo de quem mexeu, quando e por quê.

## Decisão
- Duas tabelas: `stock_balances` (o saldo atual e o mínimo, uma linha por unidade e ingrediente) e `stock_movements` (cada entrada e saída, com sinal, nunca editada nem apagada). Toda mudança grava os dois na mesma transação.
- Antes de mudar um saldo, a linha é travada com `SELECT ... FOR UPDATE` (lock pessimista). Quem chega depois espera.
- A linha do saldo nasce com `INSERT ... ON CONFLICT DO NOTHING`, para duas primeiras movimentações simultâneas não baterem no índice único.
- Quando uma operação trava mais de um saldo (transferência, recebimento de compra), trava sempre em ordem crescente de (unidade, ingrediente), para não haver deadlock.
- O banco tem `CHECK (quantity >= 0)` no saldo e confere o sinal de cada tipo de movimento, como última barreira.
- Decisões de negócio da F2 (Guilherme, 2026-12-21): saídas manuais não deixam saldo negativo; ajuste recebe a contagem física; compra recebida inteira; preço total do item em centavos; transferência pela origem para qualquer unidade ativa; sem data retroativa.

## Consequências
- Ler o saldo é uma consulta simples, sem somar o histórico. Relatórios somam `stock_movements`.
- Escritas no mesmo ingrediente e unidade ficam em fila. Para uma pizzaria isso é imperceptível; seria um gargalo só com milhares de escritas por segundo no mesmo item.
- Lock otimista (`@Version`) foi descartado: num conflito ele obriga a repetir a operação, e saídas de estoque concorrentes são comuns (vários pedidos ao mesmo tempo na F3).
- O saldo e a soma dos movimentos precisam bater sempre; por isso nada fora do `StockService` altera `stock_balances`.
