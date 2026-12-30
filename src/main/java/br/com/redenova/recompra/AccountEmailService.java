package br.com.redenova.recompra;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class AccountEmailService {
    private static final Logger log = LoggerFactory.getLogger(AccountEmailService.class);
    private static final String VERIFY_EMAIL = "VERIFY_EMAIL";
    private static final String RESET_PASSWORD = "RESET_PASSWORD";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final EmailActionTokenRepository tokens;
    private final UserAccountRepository users;
    private final TransactionalEmailService email;
    private final PasswordEncoder passwords;

    public AccountEmailService(EmailActionTokenRepository tokens, UserAccountRepository users,
                               TransactionalEmailService email, PasswordEncoder passwords) {
        this.tokens = tokens;
        this.users = users;
        this.email = email;
        this.passwords = passwords;
    }

    @Transactional
    public void sendVerification(UserAccount user) {
        String raw = issue(user, VERIFY_EMAIL, Duration.ofHours(24));
        email.sendVerification(user.email, user.fullName, raw);
    }

    @Transactional
    public void verifyEmail(String raw) {
        EmailActionToken token = validToken(raw, VERIFY_EMAIL);
        UserAccount user = users.findById(token.userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link invalido ou expirado"));
        user.enabled = true;
        users.save(user);
        tokens.delete(token);
    }

    @Transactional
    public boolean requestPasswordReset(String emailAddress) {
        UserAccount user = users.findByEmailIgnoreCase(emailAddress.trim())
            .filter(account -> account.enabled).orElse(null);
        if (user == null || tokens.existsByUserIdAndPurposeAndCreatedAtAfter(
                user.id, RESET_PASSWORD, Instant.now().minusSeconds(60))) return true;
        String raw = issue(user, RESET_PASSWORD, Duration.ofHours(1));
        try {
            email.sendPasswordReset(user.email, user.fullName, raw);
            return true;
        } catch (RuntimeException exception) {
            tokens.deleteByUserIdAndPurpose(user.id, RESET_PASSWORD);
            log.error("Nao foi possivel enviar e-mail de redefinicao de senha. userId={} errorType={} reason={}",
                user.id, exception.getClass().getSimpleName(), mailFailureReason(exception));
            return false;
        }
    }

    @Transactional
    public void resetPassword(String raw, String newPassword) {
        EmailActionToken token = validToken(raw, RESET_PASSWORD);
        UserAccount user = users.findById(token.userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link invalido ou expirado"));
        user.passwordHash = passwords.encode(newPassword);
        users.save(user);
        tokens.delete(token);
    }

    private String issue(UserAccount user, String purpose, Duration lifetime) {
        tokens.deleteByUserIdAndPurpose(user.id, purpose);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        EmailActionToken token = new EmailActionToken();
        token.userId = user.id;
        token.purpose = purpose;
        token.tokenHash = hash(raw);
        token.expiresAt = Instant.now().plus(lifetime);
        tokens.save(token);
        return raw;
    }

    private EmailActionToken validToken(String raw, String purpose) {
        if (raw == null || raw.isBlank() || raw.length() > 128) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link invalido ou expirado");
        }
        return tokens.findByTokenHashAndPurposeAndExpiresAtAfter(hash(raw), purpose, Instant.now())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link invalido ou expirado"));
    }

    private String hash(String raw) {
        try {
            return java.util.HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Nao foi possivel processar o token", exception);
        }
    }

    private String mailFailureReason(RuntimeException exception) {
        Throwable cause = exception;
        while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
        return safeFailure(cause);
    }

    private String safeFailure(Throwable failure) {
        String detail = failure.getMessage();
        if (detail == null || detail.isBlank()) return failure.getClass().getSimpleName();
        detail = detail.replaceAll("(?i)[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", "[email]")
            .replaceAll("(?i)(password|token|api.?key|smtp.?key)\\s*[:=]\\s*[^\\s,;]+", "$1=[redacted]")
            .replaceAll("(?<=://)[^/@\\s]+:[^/@\\s]+@", "[redacted]@");
        if (detail.length() > 240) detail = detail.substring(0, 240);
        return failure.getClass().getSimpleName() + ": " + detail;
    }
}
