package br.com.redenova.recompra;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pharmacies")
public class Pharmacy {
    @Id public String id;
    public String name;
    public Instant createdAt;

    @PrePersist
    void generateId() {
        if (id == null) id = UUID.randomUUID().toString();
        if (createdAt == null) createdAt = Instant.now();
    }
}
