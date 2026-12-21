# 006. Infraestrutura enxuta até existir um deploy real

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
O legado subia 10 serviços no Docker Compose (Grafana, Prometheus, Loki, Promtail, Uptime Kuma, Node Exporter, pgAdmin, além de banco, API e front) para um sistema sem usuários.

## Decisão
O Compose de desenvolvimento tem só o Postgres. A API expõe `/actuator/health` e, no perfil `prod`, escreve logs em JSON no stdout. O CI roda testes, lint e build. Monitoramento e pipeline de deploy voltam quando houver um ambiente real, numa ADR própria.

## Consequências
- Subir o ambiente local é rápido e leve.
- Sem métricas nem alertas por enquanto; aceitável sem usuários.
- A configuração antiga de monitoramento fica em `legacy/` para consulta.
