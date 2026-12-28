package br.com.redenova.recompra;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillingSubscriptionRepository extends JpaRepository<BillingSubscription, String> {
    Optional<BillingSubscription> findFirstByPharmacyIdAndStatusInOrderByCreatedAtDesc(String pharmacyId, List<String> statuses);
    Optional<BillingSubscription> findByProviderSubscriptionId(String providerSubscriptionId);
    Optional<BillingSubscription> findByExternalReference(String externalReference);
    Optional<BillingSubscription> findFirstByPharmacyIdOrderByCreatedAtDesc(String pharmacyId);
}
