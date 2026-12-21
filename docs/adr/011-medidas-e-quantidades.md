# 011. Medidas com tabela de conversão e quantidades na medida base

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
Ingredientes são comprados e consumidos em medidas diferentes (compra em kg, ficha técnica em g). Somar quantidades de medidas diferentes como números puros dá resultado errado.

## Decisão
- Medidas aceitas: kg, g, L, ml, un (sem "cx": caixa de pizza é contada em un).
- A tabela de conversão é o enum `MeasureUnit`: cada medida tem uma grandeza (massa, volume, contagem) e um fator para a medida base (g, ml, un). Fica em código, e não no banco, porque são fatores físicos que nunca mudam. Ela é publicada em `GET /api/measure-units` para o front usar os mesmos fatores.
- O tipo `Quantity` (valor + medida) só soma, subtrai e compara depois de converter, e recusa medidas de grandezas diferentes (`INCOMPATIBLE_UNITS`).
- Cada ingrediente tem a medida em que aparece na tela. A partir da F2, o banco grava as quantidades na medida base da grandeza, com 3 casas decimais.
- A medida de um ingrediente só pode mudar dentro da mesma grandeza (kg para g, nunca kg para L).

## Consequências
- Soma, ficha técnica e relatórios nunca precisam converter no banco.
- O banco guarda números maiores (25 kg vira 25000 g); a tela converte para mostrar.
- Não há conversão por embalagem ("saco de 25 kg", "caixa com 12 un"): decidido em 2026-12-21 que compras e movimentações são lançadas direto nas medidas acima.
