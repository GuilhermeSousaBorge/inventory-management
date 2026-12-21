package br.com.easyinventory.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * Corpo do POST /api/auth/login. @NotBlank gera 400 com erro por campo se vier vazio.
 */
public record LoginRequest(@NotBlank String email, @NotBlank String password) {
}
