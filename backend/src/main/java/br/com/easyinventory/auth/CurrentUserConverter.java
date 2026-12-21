package br.com.easyinventory.auth;

import java.util.UUID;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

import br.com.easyinventory.users.UserService;

/**
 * Último passo da autenticação de cada requisição (ADR 009): com o JWT já validado,
 * busca o usuário no banco pelo id. Se ele não existe mais ou foi desativado, a
 * requisição para aqui com 401, mesmo que o token ainda não tenha vencido.
 *
 * O custo é uma consulta por chave primária (com as unidades no mesmo SELECT) por
 * requisição. Em troca, desativar alguém ou mudar o perfil vale na hora.
 */
@Component
class CurrentUserConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserService userService;

    CurrentUserConverter(UserService userService) {
        this.userService = userService;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        return userService.findCurrentUser(UUID.fromString(jwt.getSubject()))
                .map(user -> new CurrentUserAuthentication(user, jwt))
                .orElseThrow(() -> new InvalidBearerTokenException("Usuário inativo ou inexistente"));
    }
}
