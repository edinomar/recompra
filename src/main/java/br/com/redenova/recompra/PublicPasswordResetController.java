package br.com.redenova.recompra;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/password-reset")
public class PublicPasswordResetController {
    private final AccountEmailService accountEmail;

    public PublicPasswordResetController(AccountEmailService accountEmail) {
        this.accountEmail = accountEmail;
    }

    @PostMapping("/request")
    public MessageResponse request(@Valid @RequestBody ResetRequest request) {
        boolean sent = accountEmail.requestPasswordReset(request.email().trim().toLowerCase(Locale.ROOT));
        if (!sent) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
            "Houve um erro ao tentar enviar o e-mail. Tente novamente mais tarde.");
        return new MessageResponse("Enviaremos um link para redefinir a senha.");
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.OK)
    public MessageResponse confirm(@Valid @RequestBody ConfirmRequest request) {
        accountEmail.resetPassword(request.token(), request.password());
        return new MessageResponse("Senha atualizada. Voce ja pode entrar com a nova senha.");
    }

    public record ResetRequest(@Email @NotBlank @Size(max = 254) String email) {}
    public record ConfirmRequest(@NotBlank String token, @NotBlank @Size(min = 12, max = 72) String password) {}
    public record MessageResponse(String message) {}
}
