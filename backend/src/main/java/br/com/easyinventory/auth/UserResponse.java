package br.com.easyinventory.auth;

import java.util.UUID;

/**
 * Como um usuário sai na API. Só os campos públicos: o hash da senha nunca sai.
 */
public record UserResponse(UUID id, String name, String email, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail().value(), user.getRole());
    }
}
