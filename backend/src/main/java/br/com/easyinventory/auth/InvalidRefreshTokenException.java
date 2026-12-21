package br.com.easyinventory.auth;

import org.springframework.http.HttpStatus;

import br.com.easyinventory.shared.error.BusinessException;

public class InvalidRefreshTokenException extends BusinessException {

    public InvalidRefreshTokenException() {
        super("Sessão expirada, entre novamente", HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN");
    }
}
