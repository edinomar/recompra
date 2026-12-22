package br.com.redenova.recompra;

import jakarta.persistence.Entity;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

@Entity
@Table(name = "medication_catalog")
public class MedicationCatalogItem {
    @Id public String id;
    @Column(name = "pharmacy_id", nullable = false) public String pharmacyId;
    @NotBlank public String name;
    public String dose;
    @Min(1) public int boxQty = 1;
    @DecimalMin("0") public double price;

    @PrePersist
    void generateId() {
        if (id == null) id = UUID.randomUUID().toString();
    }

    void copyEditableFieldsFrom(MedicationCatalogItem from) {
        name = from.name.trim();
        dose = from.dose;
        boxQty = Math.max(1, from.boxQty);
        price = Math.max(0, from.price);
    }
}
