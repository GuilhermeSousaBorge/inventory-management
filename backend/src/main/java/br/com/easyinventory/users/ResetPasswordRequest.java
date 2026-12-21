package br.com.easyinventory.users;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo de PUT /api/users/{id}/password: o admin define uma senha nova para alguém. */
public record ResetPasswordRequest(@NotBlank @Size(min = 8, max = 72) String password) {
}
