# Domínio

O Easy Inventory controla o estoque de **uma pizzaria** que pode ter **várias unidades** (lojas). O objetivo é saber quanto há de cada ingrediente em cada loja, dar baixa automática quando uma pizza é vendida, avisar quando algo está acabando e ajudar a decidir o que comprar.

## Perfis

| Perfil | Quem é | Pode |
| --- | --- | --- |
| `ADMIN` | Dono | Tudo, em todas as unidades: usuários, unidades, cadastros (ingredientes, cardápio, fornecedores, categorias), além de tudo que o gerente faz |
| `MANAGER` | Gerente | Nas unidades dele: compras, ajustes, perdas, estoque mínimo e relatórios, além de tudo que o atendente faz |
| `ATTENDANT` | Atendente | Nas unidades dele: registrar pedidos e consultar o estoque |

Gerente e atendente só enxergam as unidades a que estão vinculados. O backend garante isso em toda requisição.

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

## Em aberto

Decisões que ainda precisam do Guilherme antes da fase indicada:

- **Antes da F2: tipos de movimentação.** Proposta: entrada (compra), consumo (pedido), perda, ajuste e transferência entre unidades. Sem um tipo "perda" explícito, o relatório de desperdício depende de interpretar o motivo do ajuste, como no legado. Transferência é consequência direta da ADR 001.
- **Antes da F2: lotes com validade.** Decidido por ora que **não** haverá lotes. Consequência: o sistema não avisa vencimento por lote nem sugere usar primeiro o que vence antes.
- **Antes da F3: quando o estoque baixa.** No legado, a baixa acontece quando o pedido entra em preparo. Falta decidir se fica assim e o que acontece com o estoque quando um pedido em preparo é cancelado.
- **Antes da F1: quem cuida dos cadastros.** Acima ficou só o admin; pode fazer sentido o gerente cadastrar ingredientes e fornecedores.
