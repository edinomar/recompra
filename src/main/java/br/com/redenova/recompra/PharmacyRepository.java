package br.com.redenova.recompra;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PharmacyRepository extends JpaRepository<Pharmacy, String> {
    List<Pharmacy> findAllByOrderByNameAsc();
}
