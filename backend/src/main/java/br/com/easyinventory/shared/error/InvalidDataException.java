package br.com.easyinventory.shared.error;

import org.springframework.http.HttpStatus;

/** Dado de entrada que viola uma regra do domínio (400). */
public class InvalidDataException extends BusinessException {

    public InvalidDataException(String message, String code) {
        super(message, HttpStatus.BAD_REQUEST, code);
    }
}
