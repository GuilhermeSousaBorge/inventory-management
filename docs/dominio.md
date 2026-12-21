# Domínio

O Easy Inventory controla o estoque de **uma pizzaria** que pode ter **várias unidades** (lojas). O objetivo é saber quanto há de cada ingrediente em cada loja, dar baixa automática quando uma pizza é vendida, avisar quando algo está acabando e ajudar a decidir o que comprar.

## Perfis

| Perfil | Quem é | Pode |
| --- | --- | --- |
| `ADMIN` | Dono | Tudo, em todas as unidades: usuários e unidades, além de tudo que o gerente faz |
| `MANAGER` | Gerente | Cadastros do catálogo único (ingredientes, cardápio, fornecedores, categorias). Nas unidades dele: compras, previsão de compras, ajustes, perdas, estoque mínimo e relatórios. Além de tudo que o atendente faz |
| `ATTENDANT` | Atendente | Nas unidades dele: registrar, preparar, concluir e cancelar pedidos, consultar o estoque e o cardápio |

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
| Pedido | Venda a um cliente numa unidade, com os itens e o preço do momento | `orders`, `order_items` (F3) |
| Baixa | Saída automática dos ingredientes da ficha quando o pedido vai para o preparo | `stock_movements` (`ORDER_CONSUMPTION`) |
| Estorno | Volta dos ingredientes de um pedido cancelado em preparo | `stock_movements` (`ORDER_REVERSAL`) |
| Alerta de estoque | Ingrediente abaixo do mínimo ou com saldo negativo numa unidade; calculado na hora, sem tabela | consulta em `stock_balances` (F4) |
| Custo médio | Tudo o que se pagou por um ingrediente dividido por tudo o que se comprou, nas compras recebidas | calculado de `purchase_items` (F4) |
| Previsão de compras | Quanto comprar de cada ingrediente para cobrir os próximos dias, pela média de uso; calculada na hora | consulta em `stock_movements`, `stock_balances` e `purchases` (F5) |
| Resumo do estoque | E-mail diário com os itens em alerta das unidades da pessoa | `stock_summary_deliveries` (F5) |
| Auditoria | Registro de quem criou, editou, desativou ou entrou no sistema, e o que mudou | `audit_log` (F4) |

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
- Desperdício, descarte por validade, ajuste e transferência nunca deixam o saldo negativo (`INSUFFICIENT_STOCK`). O consumo por pedido pode deixar (veja F3).
- Ajuste de inventário: a pessoa informa a **contagem física** e o sistema grava a diferença; motivo obrigatório. Contagem igual ao saldo não gera movimento.
- Transferência: quem envia precisa ter acesso à unidade de origem; o destino é qualquer unidade ativa, mesmo fora do vínculo. Os dois movimentos são gravados juntos, com o mesmo `transferId`.
- Todo movimento tem a data e a hora em que foi registrado; não há lançamento retroativo.
- Perda e ajuste aceitam ingrediente desativado (para zerar o que sobrou); compra e transferência exigem ingrediente ativo.
- Admin e gerente registram perdas, ajustes, transferências e mínimos, nas unidades em que trabalham. O atendente consulta saldo e histórico.
- Compra: unidade, fornecedor ativo e pelo menos um item; cada ingrediente uma vez só. Cada item tem quantidade e **preço total do item em centavos**.
- Ciclo da compra: `PENDING` (pode editar) → `RECEIVED` (dá entrada de todos os itens no estoque, de uma vez) ou `CANCELED`. Não há recebimento parcial nem volta atrás.
- Compras são só de admin e gerente; o gerente vê as das unidades dele.
- Custo médio não é guardado: os relatórios (F4) calculam a partir das compras.

### Cardápio e pedidos (F3)

Decididas pelo Guilherme em 2026-12-21 (ADR 013).

- Cardápio único: preço e ficha técnica valem para todas as unidades. Admin e gerente cadastram; o atendente consulta.
- Produto: nome (único) e descrição; pelo menos uma variação. Variação: nome (único no produto), preço em centavos e ficha técnica com pelo menos um ingrediente, cada um uma vez só.
- Variação que sai do cardápio fica inativa, nunca é apagada. Pôr de volta o mesmo nome reaproveita a mesma variação.
- Ingrediente novo na ficha precisa estar ativo; o que já estava pode ficar mesmo desativado.
- Pedido: unidade, itens (variação e quantidade inteira de 1 a 99, cada variação uma vez) e observação. O item guarda o preço do momento em que entrou; mudar o cardápio não muda pedidos já feitos.
- Ciclo: `PENDING` (recebido; pode editar) → `IN_PREPARATION` (em preparo) → `COMPLETED` (concluído). Cancelar (`CANCELED`) vale a partir de recebido ou em preparo; concluído não cancela.
- Admin, gerente e atendente criam, editam, preparam, concluem e cancelam pedidos nas unidades em que trabalham.
- **Baixa:** quando o pedido vai para o preparo, sai do estoque a ficha técnica de cada item vezes a quantidade, um movimento `ORDER_CONSUMPTION` por ingrediente.
- **Saldo negativo:** a baixa por pedido pode deixar o saldo negativo, porque a pizza está sendo feita de verdade. O saldo negativo aparece como "Precisa de ajuste". Saídas manuais continuam barradas e entradas sempre passam.
- **Cancelamento em preparo:** motivo obrigatório, e quem cancela escolhe o destino dos ingredientes:
  - "voltam ao estoque" (padrão): um `ORDER_REVERSAL` por ingrediente, devolvendo exatamente o que foi baixado, mesmo que a ficha tenha mudado depois;
  - "foram descartados": `ORDER_REVERSAL` seguido de `WASTE` do mesmo tamanho. O saldo não muda, mas aquilo passa a contar como desperdício.
- Cancelamento antes do preparo não mexe no estoque; o motivo é opcional.

### Alertas, relatórios e auditoria (F4)

Decididas pelo Guilherme em 2026-12-21 (ADR 014).

- **Alerta de estoque:** calculado na hora a partir dos saldos, sem tabela de alertas. Aparece num painel no Início e num contador ao lado de "Estoque". Todos os perfis veem, nas suas unidades ativas.
  - "Precisa de ajuste": saldo negativo. Entra mesmo com o ingrediente desativado e vem primeiro.
  - "Abaixo do mínimo": saldo menor que o mínimo da unidade, só para ingrediente ativo. Saldo igual ao mínimo ainda não alerta.
  - O aviso por e-mail é o resumo diário da F5.
- **Relatórios:** só admin e gerente (o gerente vê as unidades dele). Uma unidade ou todas as que a pessoa enxerga.
  - Consumo: o que os pedidos gastaram de cada ingrediente (baixas menos estornos).
  - Perdas: desperdício e descarte por validade de cada ingrediente, separados. O descarte de um pedido cancelado em preparo conta como desperdício.
  - Vendas: pedidos concluídos, faturamento, ticket médio e ranking por produto e variação, com o preço do momento da venda.
  - "Movimentações por período" (RF06) é o filtro de datas da tela de Movimentações.
- **Custo em reais:** custo médio ponderado das compras recebidas do ingrediente até o fim do período, somando todas as unidades. Ingrediente que nunca foi comprado aparece sem custo, e o total avisa que está incompleto.
- **Período:** início e fim em dias inteiros no fuso de São Paulo, os dois incluídos; no máximo 366 dias; padrão os últimos 30. Vendas contam pela data de conclusão do pedido. Sem exportação CSV por ora.
- **Auditoria:** registra quem, quando, a ação, o registro (tipo, id e nome no momento), a unidade e o antes e depois dos campos que mudaram.
  - O que entra: criar, editar, desativar e reativar unidades, usuários, categorias, fornecedores, ingredientes e produtos (com preços e fichas); redefinir e trocar senha (sem a senha); criar, editar, receber e cancelar compras; mudar o estoque mínimo; login certo e recusado (só o e-mail digitado).
  - Movimentos de estoque e etapas do pedido não entram: já guardam quem e quando nas próprias tabelas.
  - Só o admin consulta. Nada é editado nem apagado.

### Previsão de compras e avisos (F5)

Decididas pelo Guilherme em 2026-12-21 (ADR 015).

- **Previsão:** só admin e gerente, uma unidade por vez, só ingredientes ativos.
  - Uso por dia: média dos últimos 28 dias completos (até ontem). Conta as baixas dos pedidos menos os estornos, mais o desperdício. O descarte por validade não conta.
  - Ingrediente usado há menos de 28 dias divide pelos dias que tem. Com menos de 7, aparece como "Histórico insuficiente", sem sugestão.
  - Sugestão: `média × dias a cobrir + mínimo − saldo − compras pendentes`, nunca negativa, arredondada para cima até 1 g, 1 ml ou 1 un.
  - Dias a cobrir: de 1 a 60, padrão 7, já contando o prazo de entrega. Não há prazo cadastrado por fornecedor.
  - Saldo negativo conta como zero e aparece como "Precisa de ajuste".
- **Da sugestão à compra:** os itens aparecem agrupados pelo fornecedor padrão, e um botão abre a compra preenchida, com o valor estimado pelo custo médio. Nenhuma compra é criada sozinha.
- **Resumo do estoque por e-mail:** um por dia e por pessoa, a partir das 8h (fuso de São Paulo), só quando há item negativo ou abaixo do mínimo.
  - Vai para admins e gerentes ativos; o gerente recebe só as unidades dele. O atendente não recebe.
  - Cada pessoa desliga em "Minha conta". Começa ligado. Essa preferência não entra na auditoria.
  - Se o envio falhar, o sistema tenta de novo até 11h45. Quem não tinha alerta na hora do resumo não recebe outro no mesmo dia.
- WhatsApp fica para depois.

## Tipos de movimentação

O código fica no banco e na API; o rótulo aparece na tela.

| Código | Rótulo | Efeito | Quando usar |
| --- | --- | --- | --- |
| `PURCHASE` | Entrada por compra | entra | Recebimento de uma compra |
| `ORDER_CONSUMPTION` | Consumo em pedido | sai | Baixa automática pela ficha técnica, quando o pedido vai para o preparo |
| `ORDER_REVERSAL` | Estorno de pedido | entra | Pedido cancelado em preparo: devolve o que foi baixado |
| `WASTE` | Desperdício | sai | Perda no preparo: pizza refeita, massa queimada, ingrediente derrubado. Também o descarte de um pedido cancelado em preparo (ligado ao pedido) |
| `SPOILAGE` | Descarte por validade | sai | Item jogado fora por estar vencido ou estragado |
| `ADJUSTMENT` | Ajuste de inventário | entra ou sai | Contagem física diferente do sistema; motivo obrigatório |
| `TRANSFER_OUT` | Transferência enviada | sai | Envio para outra unidade |
| `TRANSFER_IN` | Transferência recebida | entra | Recebimento de outra unidade |

- Uma transferência grava dois movimentos ligados, um em cada unidade, na mesma transação.
- Desperdício e descarte por validade ficam separados para os relatórios mostrarem cada um.
- Não há lotes com validade por ora: o sistema não avisa vencimento por lote.

## Em aberto

Nenhuma decisão pendente: a F5 é a última fase planejada.
