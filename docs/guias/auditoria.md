# Auditoria

Quem criou, editou, desativou ou entrou no sistema, e o que mudou. Módulo `audit` (F4), com o evento em `shared.audit`. A decisão está no [ADR 014](../adr/014-auditoria-por-eventos-e-relatorios-calculados.md); as regras, em [`dominio.md`](../dominio.md#alertas-relatórios-e-auditoria-f4).

## A tabela

`audit_log` (migração V5) só recebe `INSERT`:

| Coluna | Guarda |
| --- | --- |
| `occurred_at` | Quando |
| `user_id` | Quem fez (null só no login recusado) |
| `action` | `CREATED`, `UPDATED`, `DEACTIVATED`, `PASSWORD_RESET`, `RECEIVED`, `LOGIN_FAILED`... |
| `entity_type`, `entity_id` | Qual registro (`INGREDIENT` + id). Sem chave estrangeira: aponta para tabelas diferentes |
| `unit_id` | A unidade, quando a ação é de uma (compra, estoque mínimo) |
| `label` | O nome do registro naquele momento ("Mussarela"), ou o e-mail digitado no login |
| `changes` | `jsonb` com só o que mudou: `{"name": {"before": "Secos", "after": "Secos e grãos"}}` |

O `label` existe para a tela não depender do registro existir ou ter o mesmo nome hoje.

## Como uma ação vira um registro

```text
CategoryService.update
  ├─ before = CategoryResponse.from(category)      "foto" antes
  ├─ category.update(...)
  ├─ after  = CategoryResponse.from(category)      "foto" depois
  └─ events.publishEvent(AuditEvent.updated(CATEGORY, id, nome, before, after))
          │   (mesma thread, mesma transação)
          ▼
AuditListener.on(event)          descobre quem fez (SecurityContext)
          ▼
AuditService.record(event, quem) converte before/after em JSON e grava só a diferença
```

### Por que um evento

Se cada service chamasse o `AuditService`, todos os módulos dependeriam do `audit`, e o `audit` depende de `users` e `units` para mostrar nomes: um ciclo esperando para acontecer. Com o evento (`AuditEvent`, no pacote `shared`), o service só diz "aconteceu isto"; quem escuta decide o que fazer. É a mesma técnica que `users` usa para avisar o `auth` que alguém perdeu o acesso (`UserAccessRevokedEvent`).

### Por que na mesma transação

`@EventListener` comum roda **na hora**, dentro da transação de quem publicou. Se a edição falhar depois (nome repetido, por exemplo), o rollback desfaz a edição **e** o registro. A auditoria nunca diz que algo aconteceu quando não aconteceu. O `AuditService.record` usa `Propagation.MANDATORY`: sem transação aberta, o Spring recusa, em vez de gravar a auditoria sozinha.

A alternativa `@TransactionalEventListener(AFTER_COMMIT)` grava depois do commit, numa transação nova. Se essa segunda gravação falhar, a mudança fica sem registro. Para auditoria, isso é pior do que gastar alguns milissegundos a mais na transação principal.

### Quem fez

O `AuditListener` pega a pessoa do `SecurityContextHolder`, onde o Spring Security guarda o `CurrentUser` durante a requisição inteira. Assim nenhum service precisa receber o usuário só para repassar à auditoria. O login é a exceção: nessa hora ainda não há ninguém logado, então o evento traz o id.

### Só o que mudou

`AuditChanges.between(before, after)` compara os dois JSON campo a campo e guarda os diferentes. Como trabalha com JSON genérico, serve para qualquer DTO: um campo novo no `IngredientResponse` entra na auditoria sem nenhuma linha a mais. Campos aninhados (a lista de variações de um produto, com preços) são comparados inteiros.

Usar o **DTO de resposta** como foto tem um bônus de segurança: o hash da senha não está no `UserResponse`, então nunca chega à auditoria. Redefinir senha registra só o fato (`PASSWORD_RESET`, sem `changes`).

## Login recusado

Senha errada termina em `InvalidCredentialsException`, e exceção desfaz a transação, o que apagaria o registro. Por isso:

```java
@Transactional(noRollbackFor = InvalidCredentialsException.class)
public Session login(LoginRequest request) { ... }
```

Nada mais é gravado num login recusado, então manter a transação não tem efeito colateral. O registro guarda só o e-mail digitado (nunca a senha) e não diz se o e-mail existe, como a própria resposta do login.

## O que fica de fora

Movimentos de estoque (`stock_movements.created_by`) e etapas do pedido (`created_by`, `started_by`, `closed_by`) já guardam quem e quando nas próprias tabelas. Copiar para a auditoria duplicaria milhares de linhas por dia sem informação nova.

## Consulta

`GET /api/audit` (só admin), do mais novo para o mais antigo, com filtros `userId`, `entityType`, `entityId`, `action` e período em dias (`from`, `to`, padrão os últimos 30). `entityType` + `entityId` dão o histórico de um registro.

No frontend (`/auditoria`), `features/audit/format.ts` transforma cada valor em texto: objetos viram o nome, `true` vira "sim", centavos viram reais, e o que não tem regra aparece como JSON.

## Testes

- `AuditControllerTest`: criação e edição com antes e depois, operação recusada sem registro, desativar, senha fora da auditoria, login certo e errado, estoque mínimo com unidade, compra recebida, só admin.
- `AuditChangesTest`: a comparação, sem banco.
- `AuthRefreshTest` limpa o banco à mão (não é `@Transactional`); a auditoria sai antes dos usuários por causa da chave estrangeira.
