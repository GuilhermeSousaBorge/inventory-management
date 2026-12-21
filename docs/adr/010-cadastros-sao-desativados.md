# 010. Cadastros são desativados, nunca apagados

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
A partir da F2, movimentações, compras e pedidos vão apontar para unidades, usuários e ingredientes. Apagar um desses registros quebraria o histórico (ou exigiria apagar o histórico junto).

## Decisão
Unidades, usuários, categorias, fornecedores e ingredientes têm uma situação (ativo/inativo) e rotas `POST /{id}/deactivate` e `POST /{id}/activate`. Não existe `DELETE`.

- Um item inativo some das listas de escolha (não pode ser usado em algo novo), mas continua aparecendo onde já foi usado.
- Ao editar, manter uma referência que já foi desativada é permitido (ex.: corrigir o nome de um ingrediente cuja categoria foi desativada).
- As listas aceitam `?active=true|false`; sem o parâmetro, vêm todos.

## Consequências
- O histórico nunca perde a referência.
- Nomes continuam únicos mesmo entre inativos: para reaproveitar um nome, reative o item.
- Toda tela de lista tem o filtro "mostrar inativos".
