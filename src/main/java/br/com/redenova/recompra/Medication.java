package br.com.redenova.recompra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "medications")
public class Medication {
    @Id public String id;
    @Column(name = "pharmacy_id", nullable = false) public String pharmacyId;
    @Column(name = "catalog_item_id")
    public String catalogItemId;
    @NotBlank public String name;
    public String dose;
    public double perDay = 1;
    public int boxQty = 1;
    public double stock;
    public LocalDate stockDate;
    public int alertDays = 7;
    public double price;
    public LocalDate lastNotifiedOn;

    @PrePersist
    void generateId() {
        if (id == null) id = UUID.randomUUID().toString();
    }

    void copyEditableFieldsFrom(Medication from) {
        name = from.name.trim();
        dose = from.dose;
        perDay = from.perDay > 0 ? from.perDay : 1;
        boxQty = Math.max(1, from.boxQty);
        stock = Math.max(0, from.stock);
        stockDate = from.stockDate != null ? from.stockDate : LocalDate.now();
        alertDays = Math.max(1, from.alertDays);
        price = Math.max(0, from.price);
    }
}
