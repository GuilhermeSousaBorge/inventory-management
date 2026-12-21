# Respostas, erros e tipos da API

## Formato das respostas (ADR 005)

| Caso | Formato | Exemplo |
| --- | --- | --- |
| Um recurso | O próprio DTO | `{ "id": "...", "name": "Ana", "email": "...", "role": "ADMIN" }` |
| Lista | `PageResponse<T>` | `{ "content": [...], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3 }` |
| Sem corpo | `204 No Content` | logout, refresh |
| Erro | `ProblemDetail` | veja abaixo |

**DTO** (Data Transfer Object) é um `record` Java que define exatamente o que sai na resposta. `UserResponse.from(user)` copia só os campos públicos da entidade.

**`PageResponse`** existe porque o `Page` do Spring gera um JSON grande, que muda entre versões e expõe detalhes internos. `PageResponse.from(page, UserResponse::from)` converte a página de entidades em página de DTOs.

## Erros

Todo erro sai no formato **ProblemDetail** (RFC 9457), um padrão para erros em APIs HTTP, com um campo extra `code`:

```json
{
  "status": 401,
  "title": "Unauthorized",
  "detail": "E-mail ou senha inválidos",
  "instance": "/api/auth/login",
  "code": "INVALID_CREDENTIALS"
}
```

Em erro de validação vem também `errors`, um por campo:

```json
{ "status": 400, "detail": "Dados inválidos", "code": "VALIDATION_ERROR",
  "errors": [{ "field": "email", "message": "must not be blank" }] }
```

O `code` é estável e é ele que o frontend usa para decidir o que fazer. A mensagem (`detail`) é só para mostrar ao usuário e pode mudar.

### Como um erro nasce e vira resposta

```text
Service lança  new NotFoundException("Usuário não encontrado", "USER_NOT_FOUND")
        │
        ▼
GlobalExceptionHandler (@RestControllerAdvice) captura BusinessException
        │
        ▼
ProblemDetail com status 404 e code USER_NOT_FOUND
```

- `BusinessException` é a classe base: guarda o status HTTP e o `code`.
- Cada tipo de erro é uma subclasse:

| Classe | Status | Quando | Exemplo de `code` |
| --- | --- | --- | --- |
| `InvalidDataException` | 400 | Dado que fere uma regra do domínio | `INVALID_CNPJ`, `USER_UNITS_REQUIRED` |
| `NotFoundException` | 404 | Não existe, ou está fora do alcance de quem pediu | `UNIT_NOT_FOUND` |
| `ConflictException` | 409 | Repete algo que já existe | `UNIT_NAME_TAKEN`, `USER_EMAIL_TAKEN` |
| `BusinessRuleException` | 422 | Dados certos, mas a operação não é permitida | `CANNOT_CHANGE_OWN_ACCESS`, `INSUFFICIENT_STOCK`, `PURCHASE_NOT_PENDING` |
| do módulo | varia | `InvalidCredentialsException` (401) etc. | `INVALID_CREDENTIALS` |

- `GlobalExceptionHandler` estende `ResponseEntityExceptionHandler`, que já transforma os erros do próprio Spring (JSON malformado, método HTTP errado) em ProblemDetail. Ele acrescenta:
  - `BusinessException` → status e `code` da exceção;
  - validação (`@Valid`) → 400 `VALIDATION_ERROR` com `errors` por campo;
  - `AccessDeniedException` (o `@PreAuthorize` recusou o perfil) → 403 `FORBIDDEN`;
  - `DataIntegrityViolationException` (o índice único do banco barrou uma corrida entre duas requisições iguais) → 409 `CONFLICT`;
  - `?sort=` com campo inexistente → 400 `INVALID_SORT`.

- Período de relatório ou auditoria com início depois do fim, ou com mais de 366 dias → 400 `INVALID_PERIOD` (`DateRange`).

**403 ou 404?** Perfil sem permissão para a rota recebe 403 (ele sabe que a tela existe). Já um recurso de outra unidade responde 404, para não revelar que aquele id existe.

**Por que assim:** o service só lança a exceção certa e não sabe nada de HTTP. O formato da resposta é decidido num lugar só.

## OpenAPI e tipos gerados

O springdoc lê os controllers e DTOs e publica a descrição da API em `/v3/api-docs` (JSON) e uma tela interativa em `/swagger-ui`, só em dev.

O frontend gera os tipos TypeScript a partir dessa descrição:

```bash
cd frontend && npm run api:types   # precisa do backend rodando
```

Isso escreve `frontend/src/lib/api/schema.d.ts`. No código, `Schema<"UserResponse">` dá o tipo exato do DTO. Se o backend mudar um campo, o `tsc` acusa onde o front quebrou.

`OpenApiConfig` marca como obrigatórios todos os campos dos DTOs de saída (`*Response`, `PageResponse*`, as referências curtas `*Summary` e `*Ref` e, desde a F4, os relatórios `*Report`, as linhas deles `*Line` e as mudanças da auditoria `*Change`). Um DTO de saída com outro sufixo chega ao TypeScript com tudo opcional; foi o que aconteceu com os relatórios até o sufixo entrar na lista. Sem isso, o springdoc publicaria todo campo como opcional e o TypeScript obrigaria a checar `undefined` em tudo.

"Obrigatório" quer dizer que a chave sempre vem, não que nunca é `null`. Um campo que pode vir vazio, como o endereço da unidade, leva `@Schema(nullable = true)` no record:

```java
public record UnitResponse(UUID id, String name, @Schema(nullable = true) String address, boolean active)
```

No TypeScript ele vira `address: string | null`, e o compilador obriga a tela a tratar a ausência (`unit.address ?? "—"`).

## Listas: busca, filtro e paginação

Toda lista de cadastro aceita os mesmos parâmetros:

| Parâmetro | Exemplo | Efeito |
| --- | --- | --- |
| `search` | `?search=mussa` | Contém o texto, sem diferenciar maiúsculas |
| `active` | `?active=true` | Só ativos (`false`: só inativos; ausente: todos) |
| `page`, `size` | `?page=1&size=20` | Página (começa em 0) e tamanho (máximo 100) |
| `sort` | `?sort=name,desc` | Ordenação; o padrão é por nome |

No backend, `SearchPattern.contains(search)` monta o padrão do `LIKE` (`%mussa%`), escapando `%` e `_` para que sejam procurados como texto. A consulta fica no repository com `@Query`, e o filtro opcional usa `(:active is null or x.active = :active)`.

`@ApiResponse(responseCode = "204")` nos endpoints que devolvem `ResponseEntity<Void>` corrige a documentação, que de outro modo diria 200.
