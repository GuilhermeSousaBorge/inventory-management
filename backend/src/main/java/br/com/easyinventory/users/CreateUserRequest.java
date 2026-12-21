package br.com.easyinventory.users;

import java.util.Set;
import java.util.UUID;

import br.com.easyinventory.shared.security.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/users. O admin define a senha inicial e a passa à pessoa.
 *
 * Senha de 8 a 72 caracteres: o BCrypt só considera os primeiros 72 bytes, então uma
 * senha maior daria a falsa impressão de ser mais forte.
 *
 * @param unitIds obrigatório para gerente e atendente; ignorado para admin
 */
public record CreateUserRequest(
        @NotBlank @Size(max = User.NAME_MAX_LENGTH) String name,
        @NotBlank String email,
        @NotNull Role role,
        @NotBlank @Size(min = 8, max = 72) String password,
        Set<UUID> unitIds) {
}
