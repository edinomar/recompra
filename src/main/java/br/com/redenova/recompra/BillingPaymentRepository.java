package br.com.redenova.recompra;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillingPaymentRepository extends JpaRepository<BillingPayment, String> {
    List<BillingPayment> findAllBySubscriptionIdOrderByCreatedAtDesc(String subscriptionId);
}
