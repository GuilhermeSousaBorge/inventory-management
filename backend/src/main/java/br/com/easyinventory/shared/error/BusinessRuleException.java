package br.com.easyinventory.shared.error;

import org.springframework.http.HttpStatus;

/**
 * Os dados estão certos, mas a operação fere uma regra de negócio (422).
 * Exemplo: o admin tentar desativar a si mesmo.
 */
public class BusinessRuleException extends BusinessException {

    public BusinessRuleException(String message, String code) {
        super(message, HttpStatus.UNPROCESSABLE_CONTENT, code);
    }
}
