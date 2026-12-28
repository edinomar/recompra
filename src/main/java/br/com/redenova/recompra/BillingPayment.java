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
@Table(name = "billing_payments")
public class BillingPayment {
    @Id public String id;
    @Column(name = "subscription_id", nullable = false) public String subscriptionId;
    @Column(name = "provider_payment_id", unique = true, length = 100) public String providerPaymentId;
    @Column(nullable = false, length = 24) public String status;
    @Column(nullable = false, precision = 12, scale = 2) public BigDecimal amount;
    @Column(name = "fee_amount", precision = 12, scale = 2) public BigDecimal feeAmount;
    @Column(name = "net_amount", precision = 12, scale = 2) public BigDecimal netAmount;
    @Column(name = "approved_at") public Instant approvedAt;
    @Column(name = "provider_status", length = 60) public String providerStatus;
    @Column(name = "created_at", nullable = false) public Instant createdAt;
    @Column(name = "updated_at", nullable = false) public Instant updatedAt;

    @PrePersist void insert() {
        if (id == null) id = UUID.randomUUID().toString();
        if (createdAt == null) createdAt = Instant.now();
        updatedAt = Instant.now();
    }
    @PreUpdate void update() { updatedAt = Instant.now(); }
}
