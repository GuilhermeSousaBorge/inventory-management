package br.com.easyinventory.shared.error;

import org.springframework.http.HttpStatus;

/**
 * Base de todo erro esperado da aplicação. Vira um ProblemDetail com o mesmo status
 * e um "code" estável, que o frontend usa para decidir o que mostrar.
 */
public abstract class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected BusinessException(String message, HttpStatus status, String code) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
