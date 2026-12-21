package br.com.easyinventory.auth;

import br.com.easyinventory.users.UserResponse;

/**
 * Resultado de login e refresh dentro do backend. Os dois tokens viram cookies no
 * controller e nunca aparecem no corpo da resposta.
 */
record Session(UserResponse user, String accessToken, String refreshToken) {
}
