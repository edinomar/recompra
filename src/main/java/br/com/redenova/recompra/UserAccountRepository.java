package br.com.redenova.recompra;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, String> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    Optional<UserAccount> findByIdAndPharmacyId(String id, String pharmacyId);
    boolean existsByRole(String role);
    boolean existsByEmailIgnoreCase(String email);
    long countByPharmacyIdAndRoleAndEnabledTrue(String pharmacyId, String role);
    List<UserAccount> findAllByOrderByFullNameAsc();
    List<UserAccount> findAllByPharmacyIdOrderByFullNameAsc(String pharmacyId);
}
