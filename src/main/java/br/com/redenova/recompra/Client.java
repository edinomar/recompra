package br.com.redenova.recompra;

import jakarta.persistence.Entity;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "clients")
public class Client {
    @Id public String id;
    @Column(name = "pharmacy_id", nullable = false) public String pharmacyId;
    @NotBlank public String name;
    public String phone;
    public String cpf;
    public String notes;

    @OneToMany
    @JoinTable(
        name = "client_medications",
        joinColumns = @JoinColumn(name = "client_id"),
        inverseJoinColumns = @JoinColumn(name = "medication_id", unique = true)
    )
    public List<Medication> medications = new ArrayList<>();

    @PrePersist
    void generateId() {
        if (id == null) id = UUID.randomUUID().toString();
    }
}
