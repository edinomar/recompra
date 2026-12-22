package br.com.redenova.recompra;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MedicationRepository extends JpaRepository<Medication, String> {
    List<Medication> findAllByPharmacyIdOrderByNameAsc(String pharmacyId);
    Optional<Medication> findByIdAndPharmacyId(String id, String pharmacyId);
}
