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
@Table(name = "billing_plans")
public class BillingPlan {
    @Id public String id;
    @Column(nullable = false, length = 120) public String name;
    @Column(length = 1000) public String description;
    @Column(nullable = false, length = 60) public String category = "STANDARD";
    @Column(name = "monthly_price", nullable = false, precision = 12, scale = 2) public BigDecimal monthlyPrice;
    @Column(name = "annual_price", precision = 12, scale = 2) public BigDecimal annualPrice;
    @Column(name = "max_users") public Integer maxUsers;
    @Column(name = "max_clients") public Integer maxClients;
    @Column(name = "features_json", nullable = false, columnDefinition = "text") public String featuresJson = "[]";
    @Column(name = "trial_days", nullable = false) public int trialDays;
    @Column(nullable = false) public boolean active = true;
    @Column(name = "created_at", nullable = false) public Instant createdAt;
    @Column(name = "updated_at", nullable = false) public Instant updatedAt;

    @PrePersist
    void beforeInsert() {
        if (id == null) id = UUID.randomUUID().toString();
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void beforeUpdate() { updatedAt = Instant.now(); }
}
