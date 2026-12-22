package br.com.redenova.recompra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "app_users")
public class UserAccount {
    @Id public String id;
    @Column(nullable = false, unique = true, length = 254) public String email;
    @Column(name = "full_name", nullable = false, length = 120) public String fullName;
    @Column(name = "password_hash", nullable = false, length = 100) public String passwordHash;
    @Column(nullable = false, length = 32) public String role;
    @Column(name = "pharmacy_id") public String pharmacyId;
    @Column(nullable = false) public boolean enabled = true;
    @Column(name = "created_at", nullable = false) public Instant createdAt;

    @PrePersist
    void generateId() {
        if (id == null) id = UUID.randomUUID().toString();
        if (createdAt == null) createdAt = Instant.now();
    }
}
