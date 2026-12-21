# Estrutura do backend

## O caminho de uma requisição

```mermaid
sequenceDiagram
    participant N as Navegador
    participant F as Filtros do Spring Security
    participant C as Controller
    participant S as Service
    participant R as Repository
    participant DB as Postgres

    N->>F: GET /api/me (cookie access_token)
    F->>F: valida o JWT do cookie (inválido = 401)
    F->>C: requisição autenticada
    C->>S: userService.getById(id)
    S->>R: findById(id)
    R->>DB: SELECT ... FROM users
    DB-->>R: linha
    R-->>S: entidade User
    S-->>C: UserResponse (DTO)
    C-->>N: 200 + JSON
```

1. **Filtros do Spring Security** rodam antes de qualquer controller. Eles leem o cookie, validam o token e decidem se a requisição passa. Se não passar, o controller nem é chamado.
2. **Controller** recebe a requisição HTTP, valida o corpo (`@Valid`) e chama o service. Não tem regra de negócio.
3. **Service** tem a regra de negócio e abre a transação (`@Transactional`). Converte a entidade em DTO antes de devolver.
4. **Repository** fala com o banco. Com Spring Data, basta declarar a interface; o Spring escreve a consulta a partir do nome do método (`findByEmail`).
5. **Entidade** representa uma linha de tabela e guarda as regras de estado (`user.deactivate()`).

## Por que a entidade não sai do Service

A entidade JPA está ligada ao banco: acessar um campo "preguiçoso" (lazy) fora da transação dispara uma consulta ou um erro, e serializar a entidade em JSON pode expor campos como `passwordHash`. Por isso o Service sempre devolve um DTO (`record`), e a configuração `spring.jpa.open-in-view: false` faz qualquer acesso indevido falhar cedo, em vez de gerar consultas escondidas.

## Pacotes

Um pacote por módulo, com tudo do módulo junto:

```text
br.com.easyinventory
├── EasyInventoryApplication.java   ponto de entrada
├── shared/                         o que todos os módulos usam
│   ├── api/       PageResponse, SearchPattern, configuração do OpenAPI
│   ├── domain/    tipos de valor (Email, Cnpj, MeasureUnit, Quantity, Money), Texts e conversores
│   ├── error/     exceções de negócio e o tratador global de erros
│   ├── security/  Role e CurrentUser (quem está chamando)
│   ├── audit/     AuditEvent e os enums que todo módulo publica para a auditoria (F4)
│   └── time/      Clock com o fuso da pizzaria e o período em dias (DateRange) (F4)
├── auth/                           login, sessão, CSRF, segurança, CurrentUser a cada requisição
├── users/                          entidade User, vínculo com unidades, gestão, /api/me
├── units/                          unidades e o escopo por unidade
├── catalog/                        categorias, fornecedores, ingredientes, medidas
├── stock/                          saldos, movimentações, baixa e estorno de pedidos (F2, F3)
├── purchases/                      compras e recebimento (F2)
├── menu/                           produtos, variações e fichas técnicas (F3)
├── orders/                         pedidos e o ciclo deles (F3)
├── alerts/                         alerta de estoque baixo, calculado na hora (F4)
├── reports/                        relatórios de consumo, perdas e vendas (F4)
└── audit/                          auditoria: grava os AuditEvent e consulta (F4)
```

Quem depende de quem: `auth → users → units`; `stock → catalog, units, users`; `purchases → stock, catalog, units, users`; `menu → catalog`; `orders → menu, stock, units, users`; `alerts → stock, units`; `reports → stock, purchases, orders, catalog, units`; `audit → users, units`; e todos de `shared`. Ninguém depende de `audit`: os módulos publicam um `AuditEvent` (em `shared`) e o `audit` escuta. O `catalog` só depende de `shared`. Nenhuma seta volta: o `stock` não conhece compras nem pedidos, só recebe deles ids e quantidades (`PurchaseEntry`, `OrderEntry`).

Cada módulo novo segue o mesmo formato: `XController`, `XService`, `X` (entidade), `XRepository`, `XRequest`/`XResponse` e as exceções do módulo. Um módulo só chama outro pelo Service público dele.

## Regras de código (ADR 003)

**Entidade sem setter.** Em vez de `user.setStatus(INACTIVE)`, existe `user.deactivate()`. O método é o único jeito de mudar o estado, então a regra fica num lugar só. O construtor é privado e a criação passa por um método de fábrica (`User.create(...)`) que valida tudo; uma entidade inválida nunca existe.

O construtor `protected User() {}` existe só porque o JPA precisa dele para montar o objeto a partir do banco.

**Tipo para valor com significado.** `Email` é um `record` que valida e normaliza no construtor. Qualquer `Email` que existe no sistema já é válido e minúsculo; ninguém precisa validar de novo. O `EmailConverter` ensina o JPA a gravar e ler o tipo como texto.

**Objeto de parâmetro.** Quando um método de fábrica teria muitos `String` seguidos (fornecedor: nome, contato, telefone...), os campos viram um `record` (`SupplierData`). Assim não dá para trocar a ordem de dois textos sem o compilador perceber.

**Regras de texto num lugar só.** `Texts.required(...)` e `Texts.optional(...)` tiram espaços das pontas, recusam vazio quando é obrigatório, transformam vazio em `null` quando é opcional e limitam o tamanho. Toda entidade usa os dois.

**Sem `else`.** Em vez de `if/else` aninhado, cláusulas de guarda: verifica o caso inválido e sai (`throw` ou `return`) logo no começo. O caminho principal fica sem indentação.

## Banco e migrações

- O schema só muda por migração do **Flyway**, em `src/main/resources/db/migration/V<n>__<descricao>.sql`. O Flyway roda as migrações pendentes ao subir a aplicação e registra o que já rodou na tabela `flyway_schema_history`.
- Uma migração já aplicada **nunca é editada**. Para mudar algo, cria-se a próxima (`V2__...`).
- `ddl-auto: validate` faz o Hibernate conferir, ao subir, se as entidades batem com as tabelas. Se não baterem, a aplicação não sobe.
- Convenções: ids `UUID` gerados pela aplicação (o objeto já tem id antes de ir ao banco), datas `timestamptz` (com fuso), enums como texto com `CHECK`, nomes de constraint `<tabela>_<coluna>_<tipo>` (`users_email_uk`).

## Sem `save()` na edição

Nos services, `update`, `deactivate` e `activate` buscam a entidade, chamam o método de regra e não chamam `save()`. Dentro de uma transação, o JPA acompanha as entidades que carregou e, no commit, grava o que mudou ("dirty checking"). O `save()` só é necessário para entidades novas.

## Eventos entre módulos

O `UserService` publica `UserAccessRevokedEvent` ao desativar alguém; o `SessionRevocationListener`, no módulo auth, reage revogando as sessões. Com `@EventListener` comum, o ouvinte roda na hora e na mesma transação: se algo falhar, nada é gravado. Use evento quando a chamada direta criaria uma dependência circular entre módulos.

## Injeção de dependência

As classes recebem o que precisam pelo construtor (`public AuthService(UserRepository users, ...)`). O Spring cria cada `@Service`, `@Component`, `@Controller` uma vez e entrega as dependências. Por isso os campos são `final` e não há `@Autowired` no código de produção.

`@Value("${app.jwt.access-ttl}") Duration accessTtl` injeta um valor de configuração, já convertido para o tipo certo.
