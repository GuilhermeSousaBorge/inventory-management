# 002. Reescrita no mesmo repositório, com o código antigo em `legacy/`

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
O código antigo funcionava, mas tinha modelo de domínio com falhas (produto duplicado por tamanho, validade no ingrediente, mínimo global), segredos no repositório, tokens em `localStorage` e documentação espalhada. Não existe instalação com dados reais.

## Decisão
Reescrever do zero no mesmo repositório. O código antigo vai para `legacy/` como referência e sai quando a Fase 4 terminar. As migrações recomeçam em V1. Backend e frontend continuam lado a lado (`backend/` e `frontend/`), cada um com seu build.

## Consequências
- Limpeza completa sem perder o histórico do git.
- Partes boas do legado (lógica de estoque com lock, testes de concorrência, componentes shadcn) são trazidas uma a uma, revisadas, e não copiadas em bloco.
- Durante a reescrita o produto não fica utilizável de ponta a ponta; aceitável porque não há usuários.
