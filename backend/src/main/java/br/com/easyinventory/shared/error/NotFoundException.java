package br.com.easyinventory.shared.error;

import org.springframework.http.HttpStatus;

/** Recurso inexistente ou fora do alcance de quem pediu (404). */
public class NotFoundException extends BusinessException {

    public NotFoundException(String message, String code) {
        super(message, HttpStatus.NOT_FOUND, code);
    }
}
