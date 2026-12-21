# 007. Três perfis de acesso, com escopo por unidade

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
O requisito original pedia três perfis (admin, gerente, atendente); o legado implementou só dois (dono e funcionário).

## Decisão
`ADMIN`, `MANAGER` e `ATTENDANT`, com as permissões descritas em [`dominio.md`](../dominio.md#perfis). O admin enxerga todas as unidades; gerente e atendente só as unidades a que estão vinculados (vínculo criado na Fase 1).

## Consequências
- Cada endpoint declara qual perfil pode chamá-lo, e os de unidade conferem o vínculo.
- Esconder botão por perfil no frontend é só conveniência; quem garante o acesso é o backend.
