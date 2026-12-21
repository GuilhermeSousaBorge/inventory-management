# Domínio

O Easy Inventory controla o estoque de **uma pizzaria** que pode ter **várias unidades** (lojas). O objetivo é saber quanto há de cada ingrediente em cada loja, dar baixa automática quando uma pizza é vendida, avisar quando algo está acabando e ajudar a decidir o que comprar.

## Perfis

| Perfil | Quem é | Pode |
| --- | --- | --- |
| `ADMIN` | Dono | Tudo, em todas as unidades: usuários e unidades, além de tudo que o gerente faz |
| `MANAGER` | Gerente | Cadastros do catálogo único (ingredientes, cardápio, fornecedores, categorias). Nas unidades dele: compras, ajustes, perdas, estoque mínimo e relatórios. Além de tudo que o atendente faz |
| `ATTENDANT` | Atendente | Nas unidades dele: registrar pedidos e consultar o estoque |

Gerente e atendente só enxergam o estoque, as compras e os pedidos das unidades a que estão vinculados. O backend garante isso em toda requisição.

O catálogo (ingredientes, cardápio, fornecedores, categorias) é **um só para todas as unidades**: o que o gerente cadastra vale para a pizzaria inteira. O que muda por unidade é o saldo e o estoque mínimo. Assim não há ingrediente duplicado, a transferência entre unidades funciona para qualquer item e os relatórios somam todas as lojas.

## Glossário

| Termo | Significado | Tabela (fase) |
| --- | --- | --- |
| Unidade | Uma loja física da pizzaria | `units` (F1) |
| Ingrediente | Insumo controlado no estoque (farinha, mussarela, caixa de pizza), com unidade de medida | `ingredients` (F1) |
| Unidade de medida | kg, g, L, ml, un. Conversão só entre medidas da mesma grandeza | tipo `Quantity` (F1) |
| Categoria | Agrupamento de ingredientes (laticínios, embalagens) | `categories` (F1) |
| Fornecedor | Quem vende ingredientes | `suppliers` (F1) |
| Saldo | Quantidade atual de um ingrediente numa unidade | `stock_balances` (F2) |
| Estoque mínimo | Quantidade abaixo da qual a unidade precisa repor; definido por ingrediente e unidade | `stock_balances` (F2) |
| Movimentação | Qualquer entrada ou saída de estoque, com quem fez e por quê | `stock_movements` (F2) |
| Compra | Pedido a um fornecedor; ao ser recebida, gera entradas no estoque | `purchases` (F2) |
| Produto | Item do cardápio (Margherita, Coca-Cola) | `products` (F3) |
| Variação | Versão vendável de um produto (P, M, G ou única), com preço e ficha técnica | `product_variants` (F3) |
| Ficha técnica | Ingredientes e quantidades para produzir uma variação | `recipe_items` (F3) |
| Pedido | Venda a um cliente numa unidade | `orders` (F3) |

Os nomes de tabela das fases futuras são uma proposta e podem mudar quando a fase for planejada.

## Regras de negócio

As regras abaixo já estão decididas. Cada fase acrescenta as suas aqui, no mesmo PR que as implementa.

- Não existe cadastro público: o admin cria os usuários.
- Usuário inativo não entra e não renova a sessão.
- O saldo nunca é editado direto: ele só muda por uma movimentação, e toda movimentação registra quem fez e quando.
- O estoque mínimo é por ingrediente e por unidade.
- Preço e ficha técnica ficam na variação do produto, não no produto.
- Valores em dinheiro são guardados em centavos.

## Tipos de movimentação

O código fica no banco e na API; o rótulo aparece na tela.

| Código | Rótulo | Efeito | Quando usar |
| --- | --- | --- | --- |
| `PURCHASE` | Entrada por compra | entra | Recebimento de uma compra |
| `ORDER_CONSUMPTION` | Consumo em pedido | sai | Baixa automática pela ficha técnica |
| `WASTE` | Desperdício | sai | Perda no preparo: pizza refeita, massa queimada, ingrediente derrubado |
| `SPOILAGE` | Descarte por validade | sai | Item jogado fora por estar vencido ou estragado |
| `ADJUSTMENT` | Ajuste de inventário | entra ou sai | Contagem física diferente do sistema; motivo obrigatório |
| `TRANSFER_OUT` | Transferência enviada | sai | Envio para outra unidade |
| `TRANSFER_IN` | Transferência recebida | entra | Recebimento de outra unidade |

- Uma transferência grava dois movimentos ligados, um em cada unidade, na mesma transação.
- Desperdício e descarte por validade ficam separados para os relatórios mostrarem cada um.
- Não há lotes com validade por ora: o sistema não avisa vencimento por lote.

## Em aberto

Decisões que ainda precisam do Guilherme antes da fase indicada:

- **Antes da F3: estorno do cancelamento.** Decidido: o estoque baixa quando o pedido entra em preparo, e volta se o pedido for cancelado depois disso. Falta escolher como a volta é registrada (por exemplo, um movimento inverso `ORDER_REVERSAL` ou uma marcação na baixa original). As opções serão discutidas antes da F3.
