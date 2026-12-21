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
| Vínculo | Unidades em que um gerente ou atendente trabalha | `user_units` (F1) |
| Ingrediente | Insumo controlado no estoque (farinha, mussarela, caixa de pizza), com unidade de medida | `ingredients` (F1) |
| Medida | kg, g, L, ml, un. Conversão só entre medidas da mesma grandeza (ADR 011) | enum `MeasureUnit` e tipo `Quantity` (F1) |
| Categoria | Agrupamento de ingredientes (laticínios, embalagens) | `categories` (F1) |
| Fornecedor | Quem vende ingredientes | `suppliers` (F1) |
| Saldo | Quantidade atual de um ingrediente numa unidade | `stock_balances` (F2) |
| Estoque mínimo | Quantidade abaixo da qual a unidade precisa repor; definido por ingrediente e unidade | `stock_balances` (F2) |
| Movimentação | Qualquer entrada ou saída de estoque, com quem fez e por quê | `stock_movements` (F2) |
| Compra | Pedido a um fornecedor; ao ser recebida, gera entradas no estoque | `purchases`, `purchase_items` (F2) |
| Produto | Item do cardápio (Margherita, Coca-Cola) | `products` (F3) |
| Variação | Versão vendável de um produto (P, M, G ou única), com preço e ficha técnica | `product_variants` (F3) |
| Ficha técnica | Ingredientes e quantidades para produzir uma variação | `recipe_items` (F3) |
| Pedido | Venda a um cliente numa unidade | `orders` (F3) |

Os nomes de tabela das fases futuras são uma proposta e podem mudar quando a fase for planejada.

## Regras de negócio

As regras abaixo já estão decididas. Cada fase acrescenta as suas aqui, no mesmo PR que as implementa.

- Não existe cadastro público: o admin cria os usuários.
- Usuário inativo não entra e não renova a sessão.
- Desativar alguém, mudar o perfil ou redefinir a senha corta o acesso na hora, inclusive de quem já estava logado (ADR 009).
- O saldo nunca é editado direto: ele só muda por uma movimentação, e toda movimentação registra quem fez e quando.
- O estoque mínimo é por ingrediente e por unidade.
- Preço e ficha técnica ficam na variação do produto, não no produto.
- Valores em dinheiro são guardados em centavos.

### Unidades e usuários (F1)

- Só o admin cria, edita, desativa e reativa unidades e usuários.
- Gerente e atendente precisam estar vinculados a pelo menos uma unidade. O admin não tem vínculo: enxerga todas.
- Gerente e atendente só veem as próprias unidades, e só as ativas. Unidade de outra pessoa responde 404 (não revela que existe).
- O admin define a senha inicial de cada usuário e pode redefini-la. Cada um troca a própria senha em "Minha conta", informando a atual. A troca no primeiro acesso não é obrigatória.
- Senha de 8 a 72 caracteres (o BCrypt ignora o que passa de 72 bytes).
- O admin não pode desativar a si mesmo nem mudar o próprio perfil, para a pizzaria nunca ficar sem admin.
- Nome de unidade e e-mail de usuário são únicos, sem diferenciar maiúsculas.

### Catálogo (F1)

- Admin e gerente criam, editam, desativam e reativam categorias, fornecedores e ingredientes; o atendente só consulta.
- Nada é apagado: cadastros são desativados e reativados (ADR 010).
- Categoria: nome (único) e descrição opcional.
- Fornecedor: nome, CNPJ opcional (validado, aceita o formato alfanumérico de 2026, único quando informado), contato, telefone e e-mail.
- Ingrediente: nome (único), categoria (obrigatória), medida, fornecedor padrão (opcional) e descrição. Saldo, estoque mínimo e custo ficam para a F2; validade não existe (sem lotes).
- Categoria e fornecedor escolhidos num ingrediente precisam estar ativos; ao editar, manter os atuais é permitido mesmo se foram desativados.
- A medida de um ingrediente só muda dentro da mesma grandeza (kg para g, nunca kg para L).
- Não há cadastro de embalagens ("saco de 25 kg", "caixa com 12 un"): compras e movimentações são lançadas direto em kg, g, L, ml ou un.

### Estoque, movimentações e compras (F2)

- O saldo e o estoque mínimo são por ingrediente e por unidade. Ingrediente que a unidade nunca movimentou aparece com saldo zero.
- O banco guarda quantidades na medida base (g, ml, un). A pessoa pode lançar em qualquer medida da mesma grandeza do ingrediente (comprar em kg um ingrediente controlado em g); outra grandeza é recusada.
- Desperdício, descarte por validade, ajuste e transferência nunca deixam o saldo negativo (`INSUFFICIENT_STOCK`). O consumo por pedido será decidido na F3.
- Ajuste de inventário: a pessoa informa a **contagem física** e o sistema grava a diferença; motivo obrigatório. Contagem igual ao saldo não gera movimento.
- Transferência: quem envia precisa ter acesso à unidade de origem; o destino é qualquer unidade ativa, mesmo fora do vínculo. Os dois movimentos são gravados juntos, com o mesmo `transferId`.
- Todo movimento tem a data e a hora em que foi registrado; não há lançamento retroativo.
- Perda e ajuste aceitam ingrediente desativado (para zerar o que sobrou); compra e transferência exigem ingrediente ativo.
- Admin e gerente registram perdas, ajustes, transferências e mínimos, nas unidades em que trabalham. O atendente consulta saldo e histórico.
- Compra: unidade, fornecedor ativo e pelo menos um item; cada ingrediente uma vez só. Cada item tem quantidade e **preço total do item em centavos**.
- Ciclo da compra: `PENDING` (pode editar) → `RECEIVED` (dá entrada de todos os itens no estoque, de uma vez) ou `CANCELED`. Não há recebimento parcial nem volta atrás.
- Compras são só de admin e gerente; o gerente vê as das unidades dele.
- Custo médio não é guardado: os relatórios (F4) calculam a partir das compras.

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
