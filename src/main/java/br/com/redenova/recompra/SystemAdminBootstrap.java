package br.com.redenova.recompra;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class SystemAdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SystemAdminBootstrap.class);
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;
    private final String email;
    private final String name;
    private final String password;

    public SystemAdminBootstrap(UserAccountRepository users, PasswordEncoder passwords,
                                @Value("${recompra.bootstrap-admin.email:}") String email,
                                @Value("${recompra.bootstrap-admin.name:Administrador do sistema}") String name,
                                @Value("${recompra.bootstrap-admin.password:}") String password) {
        this.users = users;
        this.passwords = passwords;
        this.email = email;
        this.name = name;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByRole("SYSTEM_ADMIN")) return;
        if (email.isBlank() || password.length() < 12) {
            throw new IllegalStateException("Defina SYSTEM_ADMIN_EMAIL e uma SYSTEM_ADMIN_PASSWORD com pelo menos 12 caracteres para criar o primeiro administrador.");
        }
        UserAccount admin = new UserAccount();
        admin.email = email.trim().toLowerCase(Locale.ROOT);
        admin.fullName = name.trim().isBlank() ? "Administrador do sistema" : name.trim();
        admin.passwordHash = passwords.encode(password);
        admin.role = "SYSTEM_ADMIN";
        users.save(admin);
        log.info("Administrador inicial criado. userId={}", admin.id);
    }
}
