package br.com.redenova.recompra;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MedicationCatalogRepository extends JpaRepository<MedicationCatalogItem, String> {
}
