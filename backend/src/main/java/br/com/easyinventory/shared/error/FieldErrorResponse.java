package br.com.easyinventory.shared.error;

/**
 * Um erro de validação de um campo, como sai na lista "errors" do ProblemDetail.
 */
public record FieldErrorResponse(String field, String message) {
}
