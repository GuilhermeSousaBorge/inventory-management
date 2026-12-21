package br.com.easyinventory.auth;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.easyinventory.shared.error.NotFoundException;

/**
 * Consultas de usuário. Na F1 ganha a gestão de usuários (criar, editar, desativar).
 */
@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserResponse getById(UUID id) {
        return userRepository.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("Usuário não encontrado", "USER_NOT_FOUND"));
    }
}
