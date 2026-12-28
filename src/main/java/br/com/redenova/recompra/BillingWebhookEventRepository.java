package br.com.redenova.recompra;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillingWebhookEventRepository extends JpaRepository<BillingWebhookEvent, String> {
    Optional<BillingWebhookEvent> findByProviderEventId(String providerEventId);
    List<BillingWebhookEvent> findAllByOrderByReceivedAtDesc();
}
