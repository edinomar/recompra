package br.com.redenova.recompra;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailActionTokenRepository extends JpaRepository<EmailActionToken, String> {
    Optional<EmailActionToken> findByTokenHashAndPurposeAndExpiresAtAfter(String tokenHash, String purpose, Instant now);
    boolean existsByUserIdAndPurposeAndCreatedAtAfter(String userId, String purpose, Instant createdAt);
    void deleteByUserIdAndPurpose(String userId, String purpose);
}
