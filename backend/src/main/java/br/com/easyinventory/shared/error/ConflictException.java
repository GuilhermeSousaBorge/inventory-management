package br.com.easyinventory.shared.error;

import org.springframework.http.HttpStatus;

/** O pedido bate com algo que já existe, como um nome ou e-mail repetido (409). */
public class ConflictException extends BusinessException {

    public ConflictException(String message, String code) {
        super(message, HttpStatus.CONFLICT, code);
    }
}
