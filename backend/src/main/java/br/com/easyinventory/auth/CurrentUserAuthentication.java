package br.com.easyinventory.auth;

import java.util.List;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import br.com.easyinventory.shared.security.CurrentUser;

/**
 * O "crachá" que o Spring Security guarda durante a requisição. O principal é o
 * CurrentUser (o que os controllers recebem em @AuthenticationPrincipal) e a
 * permissão é ROLE_<perfil>, que é o que hasRole('ADMIN') procura.
 */
class CurrentUserAuthentication extends AbstractAuthenticationToken {

    private final CurrentUser user;
    private final Jwt jwt;

    CurrentUserAuthentication(CurrentUser user, Jwt jwt) {
        super(List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
        this.user = user;
        this.jwt = jwt;
        setAuthenticated(true);
    }

    @Override
    public CurrentUser getPrincipal() {
        return user;
    }

    @Override
    public Jwt getCredentials() {
        return jwt;
    }
}
