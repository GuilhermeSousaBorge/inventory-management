package br.com.easyinventory.auth;

import org.springframework.http.HttpStatus;

import br.com.easyinventory.shared.error.BusinessException;

/** Mesma resposta para e-mail inexistente, senha errada e usuário inativo. */
public class InvalidCredentialsException extends BusinessException {

    public InvalidCredentialsException() {
        super("E-mail ou senha inválidos", HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
    }
}
