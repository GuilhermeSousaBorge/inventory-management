# Usuários e unidades

Como o sistema sabe quem é cada pessoa, em quais lojas ela trabalha e o que pode fazer. Regras completas em [`dominio.md`](../dominio.md#unidades-e-usuários-f1).

## As peças

| Peça | Módulo | Papel |
| --- | --- | --- |
| `Unit`, `UnitService`, `UnitController` | units | Cadastro de unidades e o filtro "só as suas" |
| `User` | users | Entidade com perfil, situação e o conjunto de unidades (`unitIds`) |
| `UserService`, `UserController` | users | Gestão de usuários (admin) e as consultas que o auth usa |
| `MeController` | users | `GET /api/me`, `PUT /api/me/password` e `PUT /api/me/notifications` (resumo por e-mail, [previsao-e-avisos.md](previsao-e-avisos.md#ligar-e-desligar)) |
| `CurrentUser` | shared/security | Quem está chamando: id, perfil e unidades |
| `CurrentUserConverter` | auth | Monta o `CurrentUser` a partir do banco em toda requisição |
| `UserAccessRevokedEvent` + `SessionRevocationListener` | users → auth | Derruba as sessões quando o acesso muda |

## O vínculo com unidades

A tabela `user_units` liga usuário e unidade (muitos para muitos). Na entidade, o vínculo é só um conjunto de ids:

```java
@ElementCollection
@CollectionTable(name = "user_units", joinColumns = @JoinColumn(name = "user_id"))
@Column(name = "unit_id")
@BatchSize(size = 100)
private Set<UUID> unitIds = new HashSet<>();
```

**Por que ids e não `Set<Unit>`:** com `Set<Unit>`, o módulo users dependeria da entidade do módulo units e poderia, sem querer, alterar uma unidade pelo usuário. Com ids, quem confere se a unidade existe e está ativa é o `UnitService`, pela porta pública dele.

**`@BatchSize`:** numa lista de 20 usuários, sem ele o Hibernate faria uma consulta de unidades por usuário (o problema "N+1"). Com ele, faz uma só, com `WHERE user_id IN (...)`.

**Regra na entidade:** `User.update()` chama `assignUnits()`, que limpa o vínculo do admin (ele vê tudo) e recusa gerente ou atendente sem unidade (`USER_UNITS_REQUIRED`). Como a regra mora na entidade, nenhum caminho de código consegue gravar um gerente sem unidade.

## Escopo por unidade

O `CurrentUser` sabe responder a pergunta central do ADR 001:

```java
public boolean canAccessUnit(UUID unitId) {
    if (isAdmin()) {
        return true;
    }
    return unitIds.contains(unitId);
}
```

O `UnitService` usa isso para:

- `list()`: o admin recebe todas; os demais recebem só as suas, e só as ativas.
- `get()` e `requireAccess()`: unidade fora do alcance responde **404**, não 403. Assim ninguém descobre ids de lojas alheias tentando.

Todo service de estoque, compra e pedido chama `unitService.requireAccess(user, unitId)` antes de mudar qualquer coisa (unidade no alcance e ativa), e `requireVisible` antes de ler (o admin também lê unidades desativadas). Esse é o ponto único que garante o escopo.

## Gestão de usuários

Só o admin (`@PreAuthorize("hasRole('ADMIN')")` na classe `UserController`).

| Rota | Faz |
| --- | --- |
| `GET /api/users?search=&active=` | Lista, buscando por nome ou e-mail |
| `POST /api/users` | Cria, com senha inicial |
| `PUT /api/users/{id}` | Edita nome, e-mail, perfil e unidades |
| `POST /api/users/{id}/deactivate` e `/activate` | Desativa e reativa |
| `PUT /api/users/{id}/password` | Redefine a senha |

Regras que valem a pena entender:

- **Unidades novas precisam estar ativas, as antigas não.** Se a loja onde a Bia trabalhava foi desativada, editar o nome da Bia não pode virar erro. O service calcula só as unidades acrescentadas e confere essas.
- **O admin não mexe no próprio acesso.** Desativar a si mesmo ou mudar o próprio perfil dá 422 `CANNOT_CHANGE_OWN_ACCESS`. Sem isso, o único admin poderia trancar a pizzaria para fora do sistema.
- **Mudou o acesso, caem as sessões.** Desativar, mudar o perfil ou redefinir a senha publica `UserAccessRevokedEvent`. Junto com a checagem a cada requisição ([autenticacao.md](autenticacao.md#requisições-autenticadas)), a pessoa perde o acesso na hora.

## Senhas

- Guardadas só como hash BCrypt (`PasswordEncoder`).
- De 8 a 72 caracteres. O limite de 72 existe porque o BCrypt ignora o que passa de 72 bytes: uma senha maior daria a falsa impressão de ser mais forte.
- O usuário troca a própria senha informando a atual. Quem encontrar um computador com a sessão aberta não consegue trocar a senha e tomar a conta.

## Na tela

- `features/units/` e `features/users/`, montadas com as peças de `components/resource/` ([frontend-estrutura.md](frontend-estrutura.md#telas-de-cadastro)).
- O formulário de usuário só mostra as unidades para gerente e atendente, e trava o perfil quando o admin edita a si mesmo.
- O menu (`components/app-nav.tsx`) mostra "Usuários" só para o admin.
