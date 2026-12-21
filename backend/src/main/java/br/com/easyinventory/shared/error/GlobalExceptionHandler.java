package br.com.easyinventory.shared.error;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.hibernate.query.sqm.PathElementException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Todo erro sai como ProblemDetail (RFC 9457) com um "code" estável (ADR 005).
 * Os erros do próprio Spring MVC (JSON malformado, método errado etc.) já saem
 * como ProblemDetail pela classe base.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ex.getBody();
        List<FieldErrorResponse> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldErrorResponse(error.getField(), error.getDefaultMessage()))
                .toList();
        problem.setDetail("Dados inválidos");
        problem.setProperty("code", "VALIDATION_ERROR");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusiness(BusinessException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
        problem.setProperty("code", ex.getCode());
        return problem;
    }

    /**
     * @PreAuthorize negou: a pessoa está logada, mas o perfil dela não pode fazer isso (403).
     * Sem este handler o Spring Security responderia 403 com corpo vazio.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN, "Seu perfil não permite esta ação", "FORBIDDEN");
    }

    /**
     * Rede de segurança para a corrida entre duas requisições iguais: as duas passam na
     * checagem do service (nome ainda livre), mas o índice único do banco barra a segunda.
     * Sem isto ela viraria 500.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        return problem(HttpStatus.CONFLICT, "O registro conflita com outro já existente", "CONFLICT");
    }

    /**
     * ?sort=campoQueNaoExiste numa listagem é erro de quem chamou (400), não do servidor.
     * Em consultas derivadas do nome do método o Spring Data lança PropertyReferenceException;
     * em consultas com @Query o Hibernate só descobre ao montar o ORDER BY e lança
     * PathElementException, embrulhada numa InvalidDataAccessApiUsageException.
     */
    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail handleInvalidSort(PropertyReferenceException ex) {
        return invalidSort();
    }

    @ExceptionHandler(InvalidDataAccessApiUsageException.class)
    public ProblemDetail handleInvalidQuery(InvalidDataAccessApiUsageException ex) {
        if (ex.getMostSpecificCause() instanceof PathElementException) {
            return invalidSort();
        }
        throw ex;
    }

    private static ProblemDetail invalidSort() {
        return problem(HttpStatus.BAD_REQUEST, "Campo de ordenação inválido", "INVALID_SORT");
    }

    private static ProblemDetail problem(HttpStatus status, String detail, String code) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }
}
