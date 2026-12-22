# Easy Inventory

Controle de estoque para **uma pizzaria com várias unidades**: ingredientes, saldos por loja, compras, ficha técnica das pizzas, baixa automática a cada pedido, alerta de estoque baixo, relatórios, previsão de compras e resumo diário por e-mail.

> **Status:** reescrita completa: fases 0 a 5 entregues. O código antigo saiu do repositório na F4; ele continua no histórico do git, nos commits anteriores à remoção.

## Stack

| Parte | Tecnologia |
| --- | --- |
| Backend | Java 21, Spring Boot 4.1, Spring Data JPA, Flyway, PostgreSQL 16 |
| Frontend | Next.js 16 (App Router), React 19, TypeScript, Tailwind 4, shadcn/ui, TanStack Query |
| Local | Docker Compose (Postgres e Mailpit) |

## Rodando localmente

Pré-requisitos: Docker, Java 21 e Node 22.

```bash
cp .env.example .env          # variáveis de desenvolvimento
docker compose up -d          # Postgres na porta 5432 e Mailpit (e-mails) em http://localhost:8025

cd backend && ./mvnw spring-boot:run     # API em http://localhost:8080 (Swagger em /swagger-ui)
cd frontend && npm install && npm run dev   # App em http://localhost:3000
```

Em dev, o backend cria o usuário `admin@easyinventory.local` com a senha de `SEED_ADMIN_PASSWORD` (padrão `admin12345`).

## Testes

```bash
cd backend && ./mvnw verify       # precisa do Docker (Testcontainers)
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
```

## Documentação

| Documento | Conteúdo |
| --- | --- |
| [docs/arquitetura.md](docs/arquitetura.md) | Módulos, camadas, regras de código, autenticação e padrão da API |
| [docs/dominio.md](docs/dominio.md) | Perfis, glossário, regras de negócio e decisões em aberto |
| [docs/fases.md](docs/fases.md) | Plano de fases e requisitos |
| [docs/adr/](docs/adr/) | Decisões de arquitetura, uma por arquivo |
| [AGENTS.md](AGENTS.md) | Como assistentes de IA trabalham neste repositório |

A documentação é atualizada no mesmo PR que muda o comportamento descrito.
