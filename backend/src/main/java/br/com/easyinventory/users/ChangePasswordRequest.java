package br.com.easyinventory.users;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo de PUT /api/me/password. Pede a senha atual para que alguém que pegou um
 * computador com a sessão aberta não consiga trocar a senha e tomar a conta.
 */
public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 8, max = 72) String newPassword) {
}
