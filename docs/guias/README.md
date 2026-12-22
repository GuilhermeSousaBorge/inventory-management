# Guias

Explicações de cada parte do Easy Inventory: o que faz, como funciona e por que foi feito assim. Servem para entender este projeto e como referência para projetos futuros.

Ordem de leitura sugerida:

| Guia | Assunto |
| --- | --- |
| [ambiente.md](ambiente.md) | Variáveis de ambiente, Docker Compose, perfis do Spring, CI |
| [backend-estrutura.md](backend-estrutura.md) | Como uma requisição atravessa o backend, camadas, pacotes, banco e migrações |
| [respostas-e-erros.md](respostas-e-erros.md) | Formato das respostas, erros com `ProblemDetail`, paginação, OpenAPI e tipos gerados |
| [autenticacao.md](autenticacao.md) | Login, cookies, CSRF, refresh rotativo, logout, do backend ao navegador |
| [usuarios-e-unidades.md](usuarios-e-unidades.md) | Perfis, vínculo com unidades, escopo por unidade, gestão de usuários e senhas |
| [cadastros.md](cadastros.md) | Catálogo (categorias, fornecedores, ingredientes), desativar em vez de apagar, medidas e `Quantity`, CNPJ |
| [estoque-e-compras.md](estoque-e-compras.md) | Saldo por unidade, movimentações, lock pessimista e ordem de locks, compras, dinheiro em centavos |
| [cardapio-e-pedidos.md](cardapio-e-pedidos.md) | Cardápio com variações e ficha técnica, ciclo do pedido, baixa no preparo, estorno, saldo negativo |
| [alertas-e-relatorios.md](alertas-e-relatorios.md) | Alerta de estoque, relatórios de consumo, perdas e vendas, custo médio ponderado, período e fuso |
| [previsao-e-avisos.md](previsao-e-avisos.md) | Previsão de compras, resumo diário por e-mail, agendamento, envio sem repetir, SMTP e Mailpit |
| [auditoria.md](auditoria.md) | Quem fez o quê: eventos do Spring na mesma transação, só o que mudou, login recusado |
| [frontend-estrutura.md](frontend-estrutura.md) | Pastas, cliente HTTP, TanStack Query, formulários, telas de cadastro, `proxy.ts` |
| [testes.md](testes.md) | Testes de unidade e de integração, Testcontainers, armadilhas encontradas |

Cada guia é atualizado no mesmo PR que muda a parte que ele descreve.
