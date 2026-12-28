package br.com.redenova.recompra;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillingPlanRepository extends JpaRepository<BillingPlan, String> {
    List<BillingPlan> findAllByOrderByNameAsc();
    List<BillingPlan> findAllByActiveTrueOrderByNameAsc();
}
