package br.com.redenova.recompra;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MedicationCatalogRepository extends JpaRepository<MedicationCatalogItem, String> {
    List<MedicationCatalogItem> findAllByPharmacyIdOrderByNameAsc(String pharmacyId);
    Optional<MedicationCatalogItem> findByIdAndPharmacyId(String id, String pharmacyId);
}
