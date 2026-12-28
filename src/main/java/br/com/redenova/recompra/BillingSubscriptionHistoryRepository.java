package br.com.redenova.recompra;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillingSubscriptionHistoryRepository extends JpaRepository<BillingSubscriptionHistory, String> {
    List<BillingSubscriptionHistory> findAllBySubscriptionIdOrderByOccurredAtDesc(String subscriptionId);
}
