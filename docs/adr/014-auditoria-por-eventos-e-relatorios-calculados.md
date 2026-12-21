# 014. Auditoria gravada por evento na mesma transação; alertas e relatórios calculados na hora

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
A F4 entrega o alerta de estoque baixo (RF03), os relatórios de consumo, perdas e vendas (RF06) e a auditoria. Guilherme aprovou as cinco recomendações em 2026-12-21. Era preciso decidir:

1. onde o alerta mora (tabela própria ou consulta aos saldos);
2. de onde vem o custo em reais dos relatórios, já que o custo médio não é guardado (F2);
3. como a auditoria é gravada sem que todo módulo dependa de um módulo `audit`.

Opções avaliadas para a auditoria:

| Opção | Prós | Contras |
| --- | --- | --- |
| **A. Tabela `audit_log` + evento do Spring na mesma transação** | Um formato só, fácil de filtrar e ler; os módulos não conhecem o `audit`; rollback desfaz o registro junto | Cada ação auditada precisa publicar o evento (uma linha no service) |
| B. Hibernate Envers | Quase sem código: versiona as entidades sozinho | Uma tabela `_aud` por entidade; difícil de juntar numa tela só; não registra login nem ações sem entidade |
| C. Chamar `AuditService` direto de cada service | Explícito | Todo módulo passa a depender do `audit`; risco de ciclo (`audit` precisa de `users` para os nomes) |
| D. `@TransactionalEventListener(AFTER_COMMIT)` | Não atrasa a transação principal | Grava numa transação separada: se falhar, a mudança fica sem registro |

## Decisão
- **Alerta calculado na hora**, sem tabela: uma consulta aos saldos (`quantity < 0` ou `quantity < minimum_quantity`). Todos os perfis veem, nas suas unidades ativas. Negativo vem primeiro e aparece mesmo com o ingrediente desativado; abaixo do mínimo só conta ingrediente ativo.
- **Relatórios calculados na hora**, sem tabela de resumo: os módulos `stock` e `orders` somam no banco (`GROUP BY`) e o módulo `reports` junta nomes, medidas e custo. Só admin e gerente; uma unidade ou todas as que a pessoa enxerga.
- **Custo médio ponderado** das compras recebidas até o fim do período, somando todas as unidades (o catálogo é único e a transferência não leva custo). Ingrediente nunca comprado fica sem custo, e o relatório avisa que o total está incompleto.
- **Período em dias** no fuso da pizzaria (`app.time-zone`, padrão `America/Sao_Paulo`), os dois dias incluídos, no máximo 366, padrão os últimos 30. Vendas contam pela data de conclusão do pedido.
- **Auditoria pela opção A.** Os services publicam um `AuditEvent` (pacote `shared.audit`) com o DTO de resposta antes e depois da mudança. O `AuditListener` (`@EventListener` síncrono) grava na mesma transação, e o `AuditService.record` exige transação aberta (`Propagation.MANDATORY`). Só os campos que mudaram vão para a coluna `changes` (`jsonb`).
- **O que é auditado:** criar, editar, desativar e reativar unidades, usuários, categorias, fornecedores, ingredientes e produtos; redefinir e trocar senha (sem a senha); criar, editar, receber e cancelar compras; mudar o estoque mínimo; login certo e recusado. Movimentos de estoque e etapas do pedido já guardam quem e quando nas próprias tabelas, então não são duplicados.
- **Login recusado** também fica registrado: o `login` usa `noRollbackFor = InvalidCredentialsException`, para a exceção não desfazer o registro.
- Só o admin consulta. Nada na auditoria é editado nem apagado.

## Consequências
- Nenhum dado novo a manter em sincronia: o alerta some sozinho quando o saldo volta ao normal, e o relatório sempre bate com o histórico.
- Um relatório de um ano lê muitos movimentos. Os índices `(unit_id, created_at)` dos movimentos e os índices parciais de pedidos concluídos e compras recebidas (V5) mantêm isso rápido para uma pizzaria; se ficar lento, o caminho é uma tabela de resumo diário.
- O custo de um período passado muda se uma compra antiga for recebida depois. É aceitável: compra é recebida no dia em que chega.
- Os relatórios não são paginados (no máximo uma linha por ingrediente ou variação). É a segunda exceção à regra de listas paginadas, depois de `GET /api/measure-units`.
- A auditoria usa o DTO de resposta como "foto" do registro: campo novo num DTO entra na auditoria sem código extra, e nada que não sai na API (hash de senha) vai para lá.
- `audit_log.user_id` tem chave estrangeira para `users`. Testes que apagam usuários precisam apagar a auditoria antes.
- Aviso por e-mail ou WhatsApp (F5) vai precisar guardar o que já foi avisado; aí sim entra uma tabela, sem mudar o alerta da tela.
