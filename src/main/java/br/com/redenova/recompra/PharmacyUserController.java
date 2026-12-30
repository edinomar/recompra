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
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/pharmacy/users")
public class PharmacyUserController {
    private static final Logger log = LoggerFactory.getLogger(PharmacyUserController.class);
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;

    public PharmacyUserController(UserAccountRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    @GetMapping
    public List<PharmacyUserResponse> list(@AuthenticationPrincipal AuthenticatedUser admin) {
        return users.findAllByPharmacyIdOrderByFullNameAsc(admin.pharmacyId()).stream()
            .map(this::toResponse).toList();
    }

    @PostMapping
    @Transactional
    public PharmacyUserResponse create(@Valid @RequestBody CreatePharmacyUserRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser admin) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma conta com este e-mail");
        }

        validateRole(request.role());

        UserAccount user = new UserAccount();
        user.email = email;
        user.fullName = request.name().trim();
        user.passwordHash = passwords.encode(request.password());
        user.role = request.role();
        user.pharmacyId = admin.pharmacyId();
        users.save(user);
        log.info("Usuário da farmácia cadastrado. userId={} pharmacyId={}", user.id, user.pharmacyId);
        return toResponse(user);
    }


    @PutMapping("/{id}")
    @Transactional
    public PharmacyUserResponse update(@PathVariable String id,
                                       @Valid @RequestBody UpdatePharmacyUserRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser admin) {
        UserAccount user = users.findByIdAndPharmacyId(id, admin.pharmacyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario nao encontrado nesta farmacia"));
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        users.findByEmailIgnoreCase(email).filter(existing -> !existing.id.equals(id)).ifPresent(existing -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ja existe uma conta com este e-mail");
        });
        validateRole(request.role());
        if (user.id.equals(admin.id()) && (!user.role.equals(request.role()) || !request.enabled())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nao pode alterar o proprio perfil ou desativar o proprio acesso");
        }
        user.email = email;
        user.fullName = request.name().trim();
        user.role = request.role();
        user.enabled = request.enabled();
        UserAccount saved = users.save(user);
        log.info("Usuario da farmacia atualizado. userId={} pharmacyId={} role={} enabled={}",
            saved.id, saved.pharmacyId, saved.role, saved.enabled);
        return toResponse(saved);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @AuthenticationPrincipal AuthenticatedUser admin) {
        UserAccount user = users.findByIdAndPharmacyId(id, admin.pharmacyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario nao encontrado nesta farmacia"));
        if (user.id.equals(admin.id())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nao e possivel excluir a propria conta");
        }
        if (user.enabled && "PHARMACY_ADMIN".equals(user.role)
                && users.countByPharmacyIdAndRoleAndEnabledTrue(admin.pharmacyId(), "PHARMACY_ADMIN") <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nao e possivel excluir o ultimo administrador ativo da farmacia");
        }
        users.delete(user);
        log.info("Usuario da farmacia excluido. userId={} pharmacyId={} byUserId={}", user.id, user.pharmacyId, admin.id());
        return ResponseEntity.noContent().build();
    }

    private void validateRole(String role) {
        if (!"PHARMACY_ADMIN".equals(role) && !"PHARMACY_USER".equals(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Perfil de farmacia invalido");
        }
    }

    private PharmacyUserResponse toResponse(UserAccount user) {
        return new PharmacyUserResponse(user.id, user.email, user.fullName, user.role, user.enabled);
    }

    public record CreatePharmacyUserRequest(@Email @NotBlank @Size(max = 254) String email,
                                            @NotBlank @Size(max = 120) String name,
                                            @NotBlank @Size(min = 12, max = 72) String password,
                                            @NotBlank String role) {}
    public record UpdatePharmacyUserRequest(@Email @NotBlank @Size(max = 254) String email,
                                            @NotBlank @Size(max = 120) String name,
                                            @NotBlank String role, boolean enabled) {}
    public record PharmacyUserResponse(String id, String email, String name, String role, boolean enabled) {}
}
