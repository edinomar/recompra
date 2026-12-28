package br.com.redenova.recompra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "billing_subscription_history")
public class BillingSubscriptionHistory {
    @Id public String id;
    @Column(name = "subscription_id", nullable = false) public String subscriptionId;
    @Column(name = "old_status", length = 24) public String oldStatus;
    @Column(name = "new_status", nullable = false, length = 24) public String newStatus;
    @Column(length = 500) public String note;
    @Column(name = "occurred_at", nullable = false) public Instant occurredAt;

    @PrePersist void insert() {
        if (id == null) id = UUID.randomUUID().toString();
        if (occurredAt == null) occurredAt = Instant.now();
    }
}
