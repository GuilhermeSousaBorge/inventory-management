# Cadastros do catálogo

Categorias, fornecedores e ingredientes formam o **catálogo**, que é um só para a pizzaria inteira (opção A do domínio): o que o gerente cadastra vale para todas as unidades. O que muda por unidade (saldo e estoque mínimo) está em [estoque-e-compras.md](estoque-e-compras.md).

## Quem pode

| Ação | Admin | Gerente | Atendente |
| --- | --- | --- | --- |
| Consultar | sim | sim | sim |
| Criar, editar, desativar, reativar | sim | sim | não (403) |

Nos controllers: `@PreAuthorize(CatalogAccess.CAN_EDIT)`, uma constante com `hasAnyRole('ADMIN', 'MANAGER')`. Fica num lugar só para a regra não ser copiada (e esquecida) em cada rota.

## Desativar em vez de apagar (ADR 010)

Não existe `DELETE`. Cada cadastro tem `active` e as rotas `POST /{id}/deactivate` e `/activate`.

- Movimentações e compras apontam para ingredientes e fornecedores; apagar um deles quebraria o histórico.
- Item inativo não pode ser escolhido em algo novo (`requireActive()` nos services), mas continua onde já foi usado.
- Ao editar um ingrediente, manter a categoria ou o fornecedor atual é permitido mesmo que tenham sido desativados. Se não fosse, nenhum ingrediente antigo poderia ter o nome corrigido.

## Nomes únicos

Categoria, ingrediente e unidade têm nome único sem diferenciar maiúsculas. São duas proteções:

1. O service pergunta antes (`existsByNameIgnoreCase`) e responde 409 com um `code` próprio (`CATEGORY_NAME_TAKEN`), que a tela mostra embaixo do campo.
2. O banco tem um índice único em `lower(name)`. Se duas requisições iguais chegarem juntas, as duas passam no passo 1, mas o banco barra a segunda; o `GlobalExceptionHandler` transforma isso em 409 `CONFLICT`.

Fornecedor pode repetir o nome (duas filiais do mesmo atacadista), mas não o CNPJ.

## Medidas e `Quantity` (ADR 011)

`MeasureUnit` é a **tabela de conversão**:

| Código | Símbolo | Grandeza | Vale na base |
| --- | --- | --- | --- |
| `KG` | kg | massa | 1000 g |
| `G` | g | massa | 1 g |
| `L` | L | volume | 1000 ml |
| `ML` | ml | volume | 1 ml |
| `UN` | un | contagem | 1 un |

Por que enum e não tabela no banco: são fatores físicos, que nunca mudam. Em código eles ficam versionados e testados, sem consulta a mais. O front recebe a mesma tabela em `GET /api/measure-units`.

`Quantity` é um valor com a sua medida. Ele só faz conta depois de converter:

```java
Quantity.of("1", KG).plus(Quantity.of("200", G));   // 1.2 kg
Quantity.of("1", KG).isSameAmountAs(Quantity.of("1000", G)); // true
Quantity.of("1", KG).convertTo(L);                   // erro INCOMPATIBLE_UNITS
```

- Usa `BigDecimal`, nunca `double`: `0.1 + 0.2` em `double` dá `0.30000000000000004`, e estoque não pode acumular erro.
- Guarda 3 casas (`setScale(3, HALF_UP)`): 0,001 kg é 1 g.
- O estoque grava sempre na medida base (`toBase()`): somas e relatórios nunca convertem. Quem converte para os outros módulos é o `IngredientSummary` (`toBase` e `fromBase`).

O ingrediente guarda a medida em que aparece na tela. Ela só muda dentro da mesma grandeza (kg para g): trocar kg por L faria o saldo gravado em gramas ser lido como mililitros.

## CNPJ

`Cnpj` é um tipo de valor, como `Email`: se existe, é válido.

- Aceita com ou sem pontuação e guarda só os 14 caracteres, em maiúsculas.
- Aceita o **CNPJ alfanumérico** que a Receita Federal começou a emitir em julho de 2026: as 12 primeiras posições podem ter letras; os 2 dígitos verificadores continuam números.
- O dígito é o módulo 11 de sempre, com um detalhe: cada caractere vale o código ASCII menos 48 (`'0'` vale 0, `'A'` vale 17). Para um CNPJ só de números, o resultado é o mesmo do cálculo antigo.
- Sai na API formatado (`12.ABC.345/01DE-35`).

## Busca

Todas as listas aceitam `search`, `active`, `page`, `size` e `sort` ([respostas-e-erros.md](respostas-e-erros.md#listas-busca-filtro-e-paginação)). Ingredientes aceitam também `categoryId`. A lista de ingredientes traz categoria e fornecedor no mesmo `SELECT` (`@EntityGraph`), em vez de uma consulta por linha.

## Na tela

`features/categories/`, `features/suppliers/` e `features/ingredients/`, montadas com as peças de `components/resource/`. O formulário de ingrediente:

- lista só categorias e fornecedores ativos, mais os atuais do ingrediente (marcados "inativo");
- ao editar, desabilita as medidas de outra grandeza;
- mostra embaixo do campo certo os erros do backend (`INVALID_CATEGORY`, `INCOMPATIBLE_UNITS`).
