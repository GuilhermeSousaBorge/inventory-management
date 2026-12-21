package br.com.easyinventory.auth;

/**
 * Situação do usuário. Só ACTIVE entra no sistema e renova a sessão.
 */
public enum UserStatus {
    ACTIVE,
    INACTIVE
}
