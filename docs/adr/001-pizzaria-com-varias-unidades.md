# 001. Produto: estoque de uma pizzaria com várias unidades

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
O sistema antigo nasceu para pizzaria, mas a tabela `units` existia sem que usuários pertencessem a nenhuma unidade. A dúvida era entre manter o foco em pizzaria ou generalizar para food service, e entre multi-unidade de verdade ou uma loja só.

## Decisão
O Easy Inventory é o controle de estoque de **uma pizzaria** (um único dono, sem multi-tenant) que pode ter **várias unidades** (lojas). Usuário é vinculado a uma ou mais unidades, e estoque, pedidos e compras são sempre de uma unidade.

## Consequências
- O vocabulário e as telas podem ser de pizzaria (tamanhos, ficha técnica, sabores).
- Toda consulta de estoque, pedido e compra filtra por unidade, e todo acesso confere se o usuário pertence a ela. É o maior custo desta decisão.
- Estoque mínimo passa a ser por unidade, não global.
- Transferência entre unidades vira uma operação de estoque a modelar na Fase 2.
- Vender para outras pizzarias exigiria multi-tenant, fora do escopo.
