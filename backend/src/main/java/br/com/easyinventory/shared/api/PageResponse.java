package br.com.easyinventory.shared.api;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * Formato único de toda lista da API (ADR 005). Nunca devolver o Page do Spring direto:
 * o JSON dele muda entre versões e expõe detalhes internos.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    /** Converte entidade em DTO dentro do Service, sem a entidade sair dele. */
    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper) {
        return from(page.map(mapper));
    }

    /**
     * Converte o conteúdo mantendo a paginação. Útil quando a página vem pronta de outro
     * módulo (o alerts recebe a página do stock e acrescenta os nomes das unidades).
     */
    public <R> PageResponse<R> map(Function<T, R> mapper) {
        return new PageResponse<>(content.stream().map(mapper).toList(), page, size, totalElements, totalPages);
    }
}
