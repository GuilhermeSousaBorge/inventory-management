# Testes

## Backend

| Tipo | Exemplo | Sobe o Spring? | Banco | Para quê |
| --- | --- | --- | --- | --- |
| Unidade | `EmailTest`, `UserTest`, `RefreshTokenTest` | Não | Nenhum | Regras de tipos e entidades; rodam em milissegundos |
| Integração | `AuthControllerTest`, `AuthRefreshTest`, `CsrfTest` | Sim | Postgres no Docker | Requisição HTTP de verdade passando por segurança, service, banco |

**Regra:** toda regra de negócio ou de acesso tem teste de integração.

### `@IntegrationTest`

Anotação própria que junta tudo que um teste de integração precisa:

- `@SpringBootTest`: sobe a aplicação inteira.
- `@AutoConfigureMockMvc`: injeta o `MockMvc`, que simula requisições HTTP sem abrir porta.
- `@Import(TestcontainersConfiguration.class)`: sobe um Postgres 16 num container Docker. O `@ServiceConnection` faz o Spring usar esse banco automaticamente.
- `@ActiveProfiles("test")`: usa `application-test.yaml`.

**Por que Postgres de verdade e não H2:** o H2 imita o Postgres, mas não é igual (índices funcionais como `lower(email)`, tipos, `CHECK`). Um teste que passa no H2 pode falhar em produção.

O Spring guarda o contexto em cache entre classes de teste com a mesma configuração, então o container e a aplicação sobem uma vez só.

### `@Transactional` nos testes

Num teste, `@Transactional` desfaz tudo no fim, deixando o banco limpo. Mas também esconde problemas de commit.

- `AuthControllerTest` usa `@Transactional`: cada teste começa limpo.
- `AuthRefreshTest` **não** usa, de propósito. O teste de reuso precisa ver se a revogação da família foi gravada de verdade apesar da exceção (`noRollbackFor`). A limpeza é feita à mão em `@BeforeEach`/`@AfterEach`.

### Armadilha: CSRF nos testes

Os testes usam `.with(csrf())` para não precisar buscar o token a cada chamada. Esse atalho troca, dentro do contexto em cache, o repositório de CSRF real por um falso que não grava cookie. O `CsrfTest` precisa do fluxo real, então usa `@DirtiesContext(classMode = BEFORE_CLASS)`, que sobe um contexto novo para ele.

### Nomes dos testes

Em português, dizendo o comportamento: `reusoDeTokenJaTrocadoRevogaAFamiliaInteira`. Se o teste falha, o nome já diz o que quebrou.

## Frontend

Vitest com Testing Library, em ambiente `jsdom` (um navegador simulado).

- `tests/client.test.ts`: o cliente HTTP, com `fetch` substituído por um mock (`vi.stubGlobal`). Confere CSRF, conversão de erro, refresh e repetição.
- `tests/login-form.test.tsx`: o formulário como o usuário usa (digita, clica, vê a mensagem). A API é substituída com `vi.spyOn(authApi, "login")`.

**Testing Library:** busca elementos como o usuário os vê (`getByLabelText("E-mail")`, `getByRole("button", { name: "Entrar" })`), não por classe CSS. Isso também verifica a acessibilidade.

## Comandos

```bash
cd backend && ./mvnw verify                      # todos (precisa de Docker)
cd backend && ./mvnw test -Dtest=AuthRefreshTest # uma classe
cd frontend && npm test                          # todos
cd frontend && npm run test:watch                # modo watch
```
