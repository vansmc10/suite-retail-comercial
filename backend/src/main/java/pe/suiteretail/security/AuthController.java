package pe.suiteretail.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record PeticionLogin(
            @NotBlank @Email String email,
            @NotBlank String password) { }

    @PostMapping("/login")
    public RespuestaLogin login(@Valid @RequestBody PeticionLogin peticion) {
        return authService.login(peticion.email(), peticion.password());
    }

    /** Devuelve la identidad del token actual. Útil para verificar la sesión. */
    @GetMapping("/yo")
    public UsuarioAutenticado yo(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return usuario;
    }
}
