package br.com.easyinventory.auth;

import org.springframework.http.HttpStatus;

import br.com.easyinventory.shared.error.BusinessException;

/**
 * Refresh ausente, inexistente, vencido, revogado ou de usuário inativo (401).
 * O front reage indo para o login.
 */
public class InvalidRefreshTokenException extends BusinessException {

    public InvalidRefreshTokenException() {
        super("Sessão expirada, entre novamente", HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN");
    }
}
