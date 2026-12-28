package br.com.redenova.recompra;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class BillingPlanController {
    private static final Logger log = LoggerFactory.getLogger(BillingPlanController.class);
    private final BillingPlanRepository plans;
    private final ObjectMapper json;

    public BillingPlanController(BillingPlanRepository plans, ObjectMapper json) {
        this.plans = plans;
        this.json = json;
    }

    @GetMapping("/billing/plans")
    public List<PlanResponse> publicPlans() {
        return plans.findAllByActiveTrueOrderByNameAsc().stream().map(this::response).toList();
    }

    @GetMapping("/admin/billing/plans")
    public List<PlanResponse> adminPlans() {
        return plans.findAllByOrderByNameAsc().stream().map(this::response).toList();
    }

    @PostMapping("/admin/billing/plans")
    @Transactional
    public PlanResponse create(@Valid @RequestBody PlanRequest request) {
        BillingPlan plan = new BillingPlan();
        apply(plan, request);
        BillingPlan saved = plans.save(plan);
        log.info("Plano de billing criado. planId={} category={} active={}", saved.id, saved.category, saved.active);
        return response(saved);
    }

    @PutMapping("/admin/billing/plans/{id}")
    @Transactional
    public PlanResponse update(@PathVariable String id, @Valid @RequestBody PlanRequest request) {
        BillingPlan plan = plans.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plano não encontrado"));
        apply(plan, request);
        BillingPlan saved = plans.save(plan);
        log.info("Plano de billing atualizado. planId={} category={} active={}", saved.id, saved.category, saved.active);
        return response(saved);
    }

    private void apply(BillingPlan plan, PlanRequest request) {
        plan.name = request.name().trim();
        plan.description = request.description() == null ? null : request.description().trim();
        plan.category = request.category().trim().toUpperCase();
        plan.monthlyPrice = request.monthlyPrice();
        plan.annualPrice = request.annualPrice();
        plan.maxUsers = request.maxUsers();
        plan.maxClients = request.maxClients();
        plan.trialDays = request.trialDays();
        plan.active = request.active();
        try {
            plan.featuresJson = json.writeValueAsString(request.features());
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Recursos do plano inválidos");
        }
    }

    private PlanResponse response(BillingPlan plan) {
        try {
            List<String> features = json.readValue(plan.featuresJson, new TypeReference<>() {});
            return new PlanResponse(plan.id, plan.name, plan.description, plan.category, plan.monthlyPrice,
                plan.annualPrice, plan.maxUsers, plan.maxClients, features, plan.trialDays, plan.active);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Recursos persistidos de plano inválidos", exception);
        }
    }

    public record PlanRequest(@NotBlank @Size(max = 120) String name,
                              @Size(max = 1000) String description,
                              @NotBlank @Size(max = 60) String category,
                              @NotNull @DecimalMin("0.00") BigDecimal monthlyPrice,
                              @DecimalMin("0.00") BigDecimal annualPrice,
                              @Min(1) Integer maxUsers,
                              @Min(1) Integer maxClients,
                              @NotNull List<@NotBlank @Size(max = 120) String> features,
                              @Min(0) int trialDays,
                              boolean active) {}

    public record PlanResponse(String id, String name, String description, String category,
                               BigDecimal monthlyPrice, BigDecimal annualPrice, Integer maxUsers,
                               Integer maxClients, List<String> features, int trialDays, boolean active) {}
}
