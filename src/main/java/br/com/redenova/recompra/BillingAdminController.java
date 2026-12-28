package br.com.redenova.recompra;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/billing")
public class BillingAdminController {
    private final BillingSubscriptionRepository subscriptions;
    private final BillingPaymentRepository payments;
    private final PharmacyRepository pharmacies;
    private final BillingPlanRepository plans;
    private final BillingService billing;
    private final BillingWebhookEventRepository events;

    public BillingAdminController(BillingSubscriptionRepository subscriptions, BillingPaymentRepository payments,
                                  PharmacyRepository pharmacies, BillingPlanRepository plans, BillingService billing,
                                  BillingWebhookEventRepository events) {
        this.subscriptions = subscriptions;
        this.payments = payments;
        this.pharmacies = pharmacies;
        this.plans = plans;
        this.billing = billing;
        this.events = events;
    }

    @GetMapping("/overview")
    public Overview overview() {
        List<BillingSubscription> all = subscriptions.findAll();
        List<BillingPayment> allPayments = payments.findAll();
        long active = all.stream().filter(s -> "ACTIVE".equals(s.status)).count();
        long trial = all.stream().filter(s -> "TRIAL".equals(s.status)).count();
        long pending = all.stream().filter(s -> "PENDING".equals(s.status)).count();
        long overdue = all.stream().filter(s -> "OVERDUE".equals(s.status)).count();
        long canceled = all.stream().filter(s -> "CANCELED".equals(s.status)).count();
        BigDecimal mrr = all.stream().filter(s -> "ACTIVE".equals(s.status))
            .map(s -> "ANNUAL".equals(s.billingPeriod) ? s.amount.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP) : s.amount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal received = allPayments.stream().filter(p -> "APPROVED".equals(p.status))
            .map(p -> p.amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal fees = allPayments.stream().filter(p -> "APPROVED".equals(p.status))
            .map(p -> p.feeAmount == null ? BigDecimal.ZERO : p.feeAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal net = allPayments.stream().filter(p -> "APPROVED".equals(p.status) && p.netAmount != null)
            .map(p -> p.netAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        long population = active + trial + pending + overdue;
        BigDecimal delinquency = population == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(overdue * 100.0 / population).setScale(2, RoundingMode.HALF_UP);
        return new Overview(mrr, received, fees, net, active, trial, pending, overdue, canceled, delinquency,
            Instant.now(), all.size(), plans.count());
    }

    @GetMapping("/subscriptions")
    public List<AdminSubscription> allSubscriptions() {
        return subscriptions.findAll().stream().sorted((a, b) -> b.createdAt.compareTo(a.createdAt)).map(s ->
            new AdminSubscription(s.id, s.pharmacyId, pharmacies.findById(s.pharmacyId).map(p -> p.name).orElse(""),
                s.planId, plans.findById(s.planId).map(p -> p.name).orElse(""), s.status,
                s.billingPeriod, s.amount, s.payerEmail, s.providerSubscriptionId, s.createdAt)).toList();
    }

    @GetMapping("/payments")
    public List<AdminPayment> allPayments() {
        return payments.findAll().stream().sorted((a, b) -> b.createdAt.compareTo(a.createdAt)).map(p -> {
            BillingSubscription subscription = subscriptions.findById(p.subscriptionId).orElse(null);
            String pharmacyId = subscription == null ? "" : subscription.pharmacyId;
            return new AdminPayment(p.id, p.providerPaymentId, pharmacyId,
                pharmacies.findById(pharmacyId).map(pharmacy -> pharmacy.name).orElse(""),
                p.status, p.amount, p.feeAmount, p.netAmount, p.providerStatus, p.approvedAt);
        }).toList();
    }

    @GetMapping("/webhook-events")
    public List<WebhookEventSummary> webhookEvents() {
        return events.findAllByOrderByReceivedAtDesc().stream().map(event -> new WebhookEventSummary(
            event.id, event.eventType, event.resourceId, event.processingStatus, event.attempts,
            event.lastError, event.receivedAt, event.processedAt)).toList();
    }

    @PostMapping("/webhook-events/{id}/retry")
    public RetryResult retryWebhook(@PathVariable String id) {
        return new RetryResult(billing.reprocessFailedEvent(id));
    }

    public record Overview(BigDecimal mrr, BigDecimal totalReceived, BigDecimal totalFees, BigDecimal totalNet,
                           long active, long trial, long pending, long overdue, long canceled,
                           BigDecimal delinquencyRate, Instant calculatedAt, long totalSubscriptions, long totalPlans) {}
    public record AdminSubscription(String id, String pharmacyId, String pharmacyName, String planId,
                                    String planName, String status, String billingPeriod, BigDecimal amount,
                                    String payerEmail, String providerSubscriptionId, Instant createdAt) {}
    public record AdminPayment(String id, String providerPaymentId, String pharmacyId, String pharmacyName,
                               String status, BigDecimal amount, BigDecimal feeAmount, BigDecimal netAmount,
                               String providerStatus, Instant approvedAt) {}
    public record WebhookEventSummary(String id, String eventType, String resourceId, String processingStatus,
                                      int attempts, String lastError, Instant receivedAt, Instant processedAt) {}
    public record RetryResult(boolean processed) {}
}
