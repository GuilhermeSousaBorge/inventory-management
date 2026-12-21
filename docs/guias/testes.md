# Testes

## Backend

| Tipo | Exemplo | Sobe o Spring? | Banco | Para quê |
| --- | --- | --- | --- | --- |
| Unidade | `EmailTest`, `CnpjTest`, `QuantityTest`, `UserTest` | Não | Nenhum | Regras de tipos e entidades; rodam em milissegundos |
| Integração | `AuthControllerTest`, `UnitControllerTest`, `AccessRevocationTest`, `IngredientControllerTest` | Sim | Postgres no Docker | Requisição HTTP de verdade passando por segurança, service, banco |

**Regra:** toda regra de negócio ou de acesso tem teste de integração.

### `@IntegrationTest`

Anotação própria que junta tudo que um teste de integração precisa:

- `@SpringBootTest`: sobe a aplicação inteira.
- `@AutoConfigureMockMvc`: injeta o `MockMvc`, que simula requisições HTTP sem abrir porta.
- `@Import(TestcontainersConfiguration.class)`: sobe um Postgres 16 num container Docker. O `@ServiceConnection` faz o Spring usar esse banco automaticamente.
- `@ActiveProfiles("test")`: usa `application-test.yaml`.

**Por que Postgres de verdade e não H2:** o H2 imita o Postgres, mas não é igual (índices funcionais como `lower(email)`, tipos, `CHECK`). Um teste que passa no H2 pode falhar em produção.

O Spring guarda o contexto em cache entre classes de teste com a mesma configuração, então o container e a aplicação sobem uma vez só.

### `TestData`: dados prontos para os testes

Quase todo teste precisa de uma unidade, de um usuário de certo perfil e de uma sessão. O `TestData` (entra pelo `@IntegrationTest`) faz isso:

```java
Cookie admin = testData.sessionOf(testData.admin("dono@pizzaria.com"));
User bia = testData.user("bia@pizzaria.com", Role.MANAGER); // ganha uma unidade nova
mockMvc.perform(get("/api/units").cookie(admin))...
```

`sessionOf(user)` gera o cookie `access_token` direto pelo `TokenService`, sem passar pelo login, o que deixa os testes mais rápidos. Os testes de login continuam fazendo o login de verdade.

### Testes de acesso

Toda regra de acesso tem teste de integração com o perfil que pode e com o que não pode. Exemplos: o atendente recebe 403 ao criar categoria; o gerente recebe 404 ao abrir a unidade de outra pessoa; o `AccessRevocationTest` prova que um access token ainda válido para de funcionar logo depois que o admin desativa o usuário.

### `@Transactional` nos testes

Num teste, `@Transactional` desfaz tudo no fim, deixando o banco limpo. Mas também esconde problemas de commit.

- `AuthControllerTest` usa `@Transactional`: cada teste começa limpo.
- `AuthRefreshTest` **não** usa, de propósito. O teste de reuso precisa ver se a revogação da família foi gravada de verdade apesar da exceção (`noRollbackFor`). A limpeza é feita à mão em `@BeforeEach`/`@AfterEach`.

### Armadilha: CSRF nos testes

Os testes usam `.with(csrf())` para não precisar buscar o token a cada chamada. Esse atalho troca, dentro do contexto em cache, o repositório de CSRF real por um falso que não grava cookie. O `CsrfTest` precisa do fluxo real, então usa `@DirtiesContext(classMode = BEFORE_CLASS)`, que sobe um contexto novo para ele.

### Teste de concorrência

`StockConcurrencyTest` prova o lock pessimista do estoque (ADR 012): 8 threads pedem 1 kg cada de um saldo de 3 kg, e exatamente 3 passam; e transferências cruzadas A→B e B→A ao mesmo tempo terminam sem deadlock.

`OrderConcurrencyTest` faz o mesmo com pedidos (ADR 013): 8 cliques simultâneos em "Preparar" no mesmo pedido dão baixa uma vez só (lock no pedido), e 8 pedidos com os mesmos ingredientes preparados juntos terminam sem deadlock e sem perder nenhuma baixa.

- Não usa `@Transactional`: cada chamada precisa da própria transação commitada, senão não haveria disputa nenhuma.
- Um `CountDownLatch` segura as threads e solta todas no mesmo instante.
- Como os dados ficam no banco, os nomes levam sufixo aleatório (`TestData.unit`, `CatalogFixtures.ingredient`). Por isso outros testes não devem contar "todos os ingredientes"; eles procuram o seu pelo id.

### `CatalogFixtures`, `MenuFixtures` e `JsonRequests`

`CatalogFixtures` cria categoria, ingrediente e fornecedor direto pelo repositório, para os testes de estoque e compras não dependerem das rotas do catálogo. `MenuFixtures` faz o mesmo com produtos: `menu.variant("Margherita", 5000, line(farinha, "300"))` devolve o id da variação, que é o que o pedido usa. `JsonRequests` tem `postJson`, `putJson` e `postEmpty` com CSRF.

### Armadilha: dados commitados por outros testes

Os testes de concorrência (`StockConcurrencyTest`, `OrderConcurrencyTest`) commitam de verdade: unidades com saldo, movimentos e pedidos ficam no banco até o fim da execução. Um teste que apague tabelas inteiras (`unitRepository.deleteAll()`) quebra na chave estrangeira, e só quando roda depois deles. Foi o que aconteceu com o `UnitControllerTest` na F3. Por isso nenhum teste apaga dados dos outros: quem precisa contar registros usa um prefixo próprio na busca, e quem procura o seu usa o id.

### Armadilha: apagar usuários

Quase toda tabela aponta para `users`: auditoria, sessões, movimentos, pedidos, envios do resumo. O `AuthRefreshTest`, que não é `@Transactional`, apagava **todos** os usuários entre um teste e outro. Isso passava ou quebrava conforme a ordem das classes: se um teste de concorrência rodava antes, os movimentos dele apontavam para usuários que não podiam sair. A ordem depende do sistema de arquivos, então passava numa máquina e falhava no CI. Agora ele apaga só o próprio usuário, pelo e-mail, com a auditoria e os tokens dele antes.

Para procurar esse tipo de dependência, rode a suíte em outra ordem: `./mvnw verify -Dsurefire.runOrder=reversealphabetical`.

### `RecordingChannel`: nenhum e-mail sai dos testes

O `RecordingChannel` entra pelo `@IntegrationTest` com `@Primary` e toma o lugar do `EmailChannel`: anota os resumos em vez de enviar. `failFor(email)` simula uma falha. Como o contexto do Spring é compartilhado, quem usa chama `reset()` antes e procura os avisos pelo e-mail da pessoa.

### Nomes dos testes

Em português, dizendo o comportamento: `reusoDeTokenJaTrocadoRevogaAFamiliaInteira`. Se o teste falha, o nome já diz o que quebrou.

## Frontend

Vitest com Testing Library, em ambiente `jsdom` (um navegador simulado).

- `tests/client.test.ts`: o cliente HTTP, com `fetch` substituído por um mock (`vi.stubGlobal`). Confere CSRF, conversão de erro, refresh e repetição.
- `tests/login-form.test.tsx`: o formulário como o usuário usa (digita, clica, vê a mensagem). A API é substituída com `vi.spyOn(authApi, "login")`.
- `tests/units-page.test.tsx`: o que cada perfil vê na tela de unidades (admin tem botões de gestão; atendente não).
- `tests/resource.test.ts`, `tests/form-errors.test.tsx`, `tests/users-schema.test.ts`: a fábrica de chamadas, o erro do backend indo para o campo certo e as regras do formulário de usuário.
- `tests/stock-page.test.tsx`, `tests/purchase-schema.test.ts`, `tests/format.test.ts`: a tela de estoque por perfil (e o selo "Precisa de ajuste"), as regras do formulário de compra e a leitura de números em pt-BR ("1,5", "R$ 12,90").
- `tests/orders-page.test.tsx`, `tests/order-schema.test.ts`: as ações que cada situação do pedido oferece, e as regras dos formulários de pedido, cancelamento e produto.

- `tests/forecast-page.test.tsx`, `tests/notification-settings.test.tsx`: a tela de previsão (grupos, compra preenchida, dias inválidos) e a opção do resumo por e-mail.

**Testing Library:** busca elementos como o usuário os vê (`getByLabelText("E-mail")`, `getByRole("button", { name: "Entrar" })`), não por classe CSS. Isso também verifica a acessibilidade.

## Comandos

```bash
cd backend && ./mvnw verify                      # todos (precisa de Docker)
cd backend && ./mvnw test -Dtest=AuthRefreshTest # uma classe
cd frontend && npm test                          # todos
cd frontend && npm run test:watch                # modo watch
```
