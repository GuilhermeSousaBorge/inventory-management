# 009. Usuário conferido no banco a cada requisição

- **Data:** 2026-12-21
- **Status:** aceita

## Contexto
O access token (JWT, 15 min) é validado só pela assinatura, sem ir ao banco. Assim, quem fosse desativado ou mudasse de perfil continuaria com o acesso antigo por até 15 minutos. O Guilherme decidiu que desativar alguém precisa cortar o acesso na hora.

Opções avaliadas:

| Opção | Custo | Janela |
| --- | --- | --- |
| Conferir o usuário no banco a cada requisição | 1 consulta por chave primária por chamada | nenhuma |
| Lista de tokens bloqueados | mesma consulta, mais uma tabela e limpeza; Redis com várias instâncias | nenhuma |
| Access token de 2 min | nenhuma consulta; 7x mais refresh | até 2 min |

## Decisão
Em toda requisição autenticada, depois de validar o JWT, o `CurrentUserConverter` busca o usuário pelo id (com as unidades no mesmo `SELECT`). Inativo ou inexistente: 401. O perfil e as unidades vêm do banco, não do token; o JWT passa a levar só o id.

Desativar, mudar o perfil ou redefinir a senha também revoga os refresh tokens do usuário (evento `UserAccessRevokedEvent`, tratado pelo módulo auth na mesma transação).

## Consequências
- Desativar ou mudar o perfil vale na próxima requisição.
- Uma consulta a mais por chamada (por chave primária, menos de 1 ms). Irrelevante no volume de uma pizzaria; se um dia pesar, um cache curto resolve, aceitando uma janela pequena.
- Os services recebem um `CurrentUser` (id, perfil, unidades) e não dependem do Spring Security.
- O refresh recusado passa a apagar os cookies, para o front não ficar preso entre `/login` e `/inicio`.
