package br.com.redenova.recompra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "billing_subscriptions")
public class BillingSubscription {
    @Id public String id;
    @Column(name = "pharmacy_id", nullable = false) public String pharmacyId;
    @Column(name = "plan_id", nullable = false) public String planId;
    @Column(name = "billing_period", nullable = false, length = 16) public String billingPeriod;
    @Column(nullable = false, length = 24) public String status;
    @Column(name = "payer_email", nullable = false, length = 254) public String payerEmail;
    @Column(name = "external_reference", nullable = false, unique = true, length = 100) public String externalReference;
    @Column(name = "provider_subscription_id", unique = true, length = 100) public String providerSubscriptionId;
    @Column(name = "checkout_url", columnDefinition = "text") public String checkoutUrl;
    @Column(nullable = false, precision = 12, scale = 2) public BigDecimal amount;
    @Column(name = "trial_ends_at") public Instant trialEndsAt;
    @Column(name = "current_period_ends_at") public Instant currentPeriodEndsAt;
    @Column(name = "next_payment_at") public Instant nextPaymentAt;
    @Column(name = "canceled_at") public Instant canceledAt;
    @Column(name = "created_at", nullable = false) public Instant createdAt;
    @Column(name = "updated_at", nullable = false) public Instant updatedAt;

    @PrePersist void insert() {
        if (id == null) id = UUID.randomUUID().toString();
        if (createdAt == null) createdAt = Instant.now();
        updatedAt = Instant.now();
    }
    @PreUpdate void update() { updatedAt = Instant.now(); }
}
