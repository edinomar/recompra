package br.com.redenova.recompra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "billing_webhook_events")
public class BillingWebhookEvent {
    @Id public String id;
    @Column(name = "provider_event_id", nullable = false, unique = true, length = 180) public String providerEventId;
    @Column(name = "event_type", nullable = false, length = 80) public String eventType;
    @Column(name = "resource_id", length = 100) public String resourceId;
    @Column(nullable = false, columnDefinition = "text") public String payload;
    @Column(name = "processing_status", nullable = false, length = 20) public String processingStatus = "RECEIVED";
    @Column(nullable = false) public int attempts;
    @Column(name = "last_error", length = 1000) public String lastError;
    @Column(name = "received_at", nullable = false) public Instant receivedAt;
    @Column(name = "processed_at") public Instant processedAt;

    @PrePersist void insert() {
        if (id == null) id = UUID.randomUUID().toString();
        if (receivedAt == null) receivedAt = Instant.now();
    }
}
