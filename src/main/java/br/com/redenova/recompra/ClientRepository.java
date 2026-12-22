package br.com.redenova.recompra;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClientRepository extends JpaRepository<Client, String> {
    @EntityGraph(attributePaths = "medications")
    List<Client> findAllByPharmacyIdOrderByNameAsc(String pharmacyId);

    @EntityGraph(attributePaths = "medications")
    List<Client> findAllByOrderByNameAsc();

    @EntityGraph(attributePaths = "medications")
    Optional<Client> findByIdAndPharmacyId(String id, String pharmacyId);
}
