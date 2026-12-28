package br.com.redenova.recompra;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private static final Logger log = LoggerFactory.getLogger(AdminController.class);
    private final PharmacyRepository pharmacies;
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;

    public AdminController(PharmacyRepository pharmacies, UserAccountRepository users, PasswordEncoder passwords) {
        this.pharmacies = pharmacies;
        this.users = users;
        this.passwords = passwords;
    }

    @GetMapping("/pharmacies")
    public List<PharmacyResponse> pharmacies() {
        return pharmacies.findAllByOrderByNameAsc().stream()
            .map(p -> new PharmacyResponse(p.id, p.name)).toList();
    }

    @PostMapping("/pharmacies")
    public PharmacyResponse createPharmacy(@Valid @RequestBody CreatePharmacyRequest request) {
        Pharmacy pharmacy = new Pharmacy();
        pharmacy.name = request.name().trim();
        pharmacies.save(pharmacy);
        log.info("Estabelecimento cadastrado pelo administrador. pharmacyId={}", pharmacy.id);
        return new PharmacyResponse(pharmacy.id, pharmacy.name);
    }

    @GetMapping("/users")
    public List<UserResponse> users() {
        return users.findAllByOrderByFullNameAsc().stream().map(this::toResponse).toList();
    }

    @PostMapping("/users")
    @Transactional
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma conta com este e-mail");
        }
        if (!request.role().equals("PHARMACY_ADMIN") && !request.role().equals("PHARMACY_USER")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Perfil de farmácia inválido");
        }
        Pharmacy pharmacy = pharmacies.findById(request.pharmacyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Farmácia não encontrada"));

        UserAccount user = new UserAccount();
        user.email = email;
        user.fullName = request.name().trim();
        user.passwordHash = passwords.encode(request.password());
        user.role = request.role();
        user.pharmacyId = pharmacy.id;
        users.save(user);
        log.info("Usuário cadastrado pelo administrador. userId={} pharmacyId={} role={}", user.id, user.pharmacyId, user.role);
        return toResponse(user);
    }

    @PutMapping("/users/{id}")
    @Transactional
    public UserResponse updateUser(@PathVariable String id, @Valid @RequestBody UpdateUserRequest request) {
        UserAccount user = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
        if (user.role.equals("SYSTEM_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O perfil do administrador global não pode ser alterado por esta tela");
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        users.findByEmailIgnoreCase(email).filter(existing -> !existing.id.equals(id)).ifPresent(existing -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma conta com este e-mail");
        });
        if (!request.role().equals("PHARMACY_ADMIN") && !request.role().equals("PHARMACY_USER")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Perfil de farmácia inválido");
        }
        Pharmacy pharmacy = pharmacies.findById(request.pharmacyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Farmácia não encontrada"));
        user.email = email;
        user.fullName = request.name().trim();
        user.role = request.role();
        user.pharmacyId = pharmacy.id;
        user.enabled = request.enabled();
        UserAccount saved = users.save(user);
        log.info("Usuário atualizado pelo administrador. userId={} pharmacyId={} role={} enabled={}",
            saved.id, saved.pharmacyId, saved.role, saved.enabled);
        return toResponse(saved);
    }

    @PostMapping("/users/{id}/reset-password")
    @Transactional
    public void resetPassword(@PathVariable String id, @Valid @RequestBody ResetPasswordRequest request) {
        UserAccount user = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
        user.passwordHash = passwords.encode(request.password());
        users.save(user);
        log.info("Senha redefinida pelo administrador. userId={}", user.id);
    }

    private UserResponse toResponse(UserAccount user) {
        String pharmacyName = user.pharmacyId == null ? null : pharmacies.findById(user.pharmacyId).map(p -> p.name).orElse(null);
        return new UserResponse(user.id, user.email, user.fullName, user.role, user.pharmacyId, pharmacyName, user.enabled);
    }

    public record CreatePharmacyRequest(@NotBlank @Size(max = 160) String name) {}
    public record CreateUserRequest(@Email @NotBlank @Size(max = 254) String email,
                                    @NotBlank @Size(max = 120) String name,
                                    @NotBlank @Size(min = 12, max = 72) String password,
                                    @NotBlank String role,
                                    @NotBlank String pharmacyId) {}
    public record UpdateUserRequest(@Email @NotBlank @Size(max = 254) String email,
                                    @NotBlank @Size(max = 120) String name,
                                    @NotBlank String role,
                                    @NotBlank String pharmacyId,
                                    boolean enabled) {}
    public record ResetPasswordRequest(@NotBlank @Size(min = 12, max = 72) String password) {}
    public record PharmacyResponse(String id, String name) {}
    public record UserResponse(String id, String email, String name, String role,
                               String pharmacyId, String pharmacyName, boolean enabled) {}
}
