package br.com.easyinventory.users;

import java.util.Set;
import java.util.UUID;

import br.com.easyinventory.shared.security.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corpo de PUT /api/users/{id}. A senha muda por rota própria, nunca aqui. */
public record UpdateUserRequest(
        @NotBlank @Size(max = User.NAME_MAX_LENGTH) String name,
        @NotBlank String email,
        @NotNull Role role,
        Set<UUID> unitIds) {
}
