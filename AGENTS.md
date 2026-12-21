# AGENTS.md

Regras para assistentes de IA (Claude, Copilot etc.) neste repositório. Leia `docs/arquitetura.md` e `docs/dominio.md` antes de propor ou fazer qualquer mudança.

## Papéis

- **O Guilherme decide.** Escopo, regras de negócio, modelo de dados e escolhas de arquitetura são dele.
- **O assistente revisa e implementa.** Antes de implementar uma decisão, aponte riscos e alternativas com clareza; depois implemente o que foi decidido, com testes e documentação.
- Se algo não está decidido (veja "Em aberto" em `docs/dominio.md`), pergunte em vez de escolher.
- O Guilherme é dev frontend estudando backend: explique o porquê das escolhas de backend nos PRs e nos comentários de código onde não for óbvio.

## Convenções

- Backend em camadas: `Controller → Service → Repository`, pacote por módulo (`br.com.easyinventory.<modulo>`). Sem ports/adapters.
- SOLID onde paga; Object Calisthenics: tipos para valores com significado, sem `else`, entidades sem setters.
- Saída sempre em `record` DTO; listas em `PageResponse<T>`; erros em `ProblemDetail` com `code`.
- Autenticação só por cookie HttpOnly; o frontend nunca manipula token.
- Tipos da API no frontend vêm de `npm run api:types`, nunca escritos à mão.
- Toda regra de negócio ou de acesso nova tem teste de integração.
- Código e nomes técnicos em inglês; textos de interface, documentação e commits em português.
- Decisão de arquitetura nova vira ADR em `docs/adr/` (modelo em `000-modelo.md`).

## Comandos

```bash
docker compose up -d
cd backend && ./mvnw verify
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
```

## Não faça

- Não altere nada em `legacy/` (é só referência).
- Não versione `.env`, segredos ou arquivos de IDE.
- Não copie código do legado sem revisar contra as regras acima.
