package br.com.easyinventory.users;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.easyinventory.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;

/**
 * O usuário logado: quem é (o front descobre a sessão por aqui),
 * a troca da própria senha e os avisos que ela quer receber.
 * Qualquer perfil pode usar.
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserService userService;

    public MeController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public UserResponse me(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser current) {
        return userService.getById(current.id());
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser current,
            @RequestBody @Valid ChangePasswordRequest request) {
        userService.changeOwnPassword(current, request);
    }

    @PutMapping("/notifications")
    public UserResponse changeNotifications(@Parameter(hidden = true) @AuthenticationPrincipal CurrentUser current,
            @RequestBody @Valid NotificationSettingsRequest request) {
        return userService.changeNotifications(current, request);
    }
}
