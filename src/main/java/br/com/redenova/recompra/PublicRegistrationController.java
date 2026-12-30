package br.com.redenova.recompra;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/public/registration")
public class PublicRegistrationController {
    private static final Logger log = LoggerFactory.getLogger(PublicRegistrationController.class);
    private final PharmacyRepository pharmacies;
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;
    private final AccountEmailService accountEmail;

    public PublicRegistrationController(PharmacyRepository pharmacies, UserAccountRepository users,
                                        PasswordEncoder passwords, AccountEmailService accountEmail) {
        this.pharmacies = pharmacies;
        this.users = users;
        this.passwords = passwords;
        this.accountEmail = accountEmail;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public RegistrationResponse register(@Valid @RequestBody RegistrationRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "J\u00e1 existe uma conta com este e-mail");
        }

        Pharmacy pharmacy = new Pharmacy();
        pharmacy.name = request.pharmacyName().trim();
        pharmacy = pharmacies.saveAndFlush(pharmacy);

        UserAccount user = new UserAccount();
        user.email = email;
        user.fullName = request.name().trim();
        user.passwordHash = passwords.encode(request.password());
        user.role = "PHARMACY_ADMIN";
        user.enabled = false;
        user.pharmacyId = pharmacy.id;
        users.save(user);
        accountEmail.sendVerification(user);

        log.info("Cadastro p\u00fablico conclu\u00eddo. userId={} pharmacyId={}", user.id, pharmacy.id);
        return new RegistrationResponse("Conta criada. Enviamos um link para confirmar seu e-mail antes do primeiro acesso.");
    }

    @PostMapping("/verify")
    @Transactional
    public RegistrationResponse verify(@RequestBody TokenRequest request) {
        accountEmail.verifyEmail(request.token());
        return new RegistrationResponse("E-mail confirmado. Agora voce pode entrar na sua conta.");
    }

    public record RegistrationRequest(@NotBlank @Size(max = 160) String pharmacyName,
                                      @NotBlank @Size(max = 120) String name,
                                      @Email @NotBlank @Size(max = 254) String email,
                                      @NotBlank @Size(min = 12, max = 72) String password) {}
    public record RegistrationResponse(String message) {}
    public record TokenRequest(@NotBlank String token) {}
}
