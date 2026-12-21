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
- Cada tipo de erro é uma subclasse: `InvalidDataException` (400), `NotFoundException` (404), e as do módulo (`InvalidCredentialsException`, 401).
- `GlobalExceptionHandler` estende `ResponseEntityExceptionHandler`, que já transforma os erros do próprio Spring (JSON malformado, método HTTP errado) em ProblemDetail. Ele só acrescenta o tratamento de `BusinessException` e o formato dos erros de validação.

**Por que assim:** o service só lança a exceção certa e não sabe nada de HTTP. O formato da resposta é decidido num lugar só.

## OpenAPI e tipos gerados

O springdoc lê os controllers e DTOs e publica a descrição da API em `/v3/api-docs` (JSON) e uma tela interativa em `/swagger-ui`, só em dev.

O frontend gera os tipos TypeScript a partir dessa descrição:

```bash
cd frontend && npm run api:types   # precisa do backend rodando
```

Isso escreve `frontend/src/lib/api/schema.d.ts`. No código, `Schema<"UserResponse">` dá o tipo exato do DTO. Se o backend mudar um campo, o `tsc` acusa onde o front quebrou.

`OpenApiConfig` marca como obrigatórios todos os campos dos DTOs de saída (`*Response`). Sem isso, o springdoc publicaria todo campo como opcional e o TypeScript obrigaria a checar `undefined` em tudo.

`@ApiResponse(responseCode = "204")` nos endpoints que devolvem `ResponseEntity<Void>` corrige a documentação, que de outro modo diria 200.
