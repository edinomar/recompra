package br.com.redenova.recompra;

import jakarta.validation.Valid;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/medications")
public class MedicationController {
    private static final Logger log = LoggerFactory.getLogger(MedicationController.class);
    private final MedicationRepository repo;

    public MedicationController(MedicationRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public List<Medication> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return repo.findAllByPharmacyIdOrderByNameAsc(user.pharmacyId());
    }

    @PostMapping
    public Medication create(@Valid @RequestBody Medication in, @AuthenticationPrincipal AuthenticatedUser user) {
        Medication m = new Medication();
        m.pharmacyId = user.pharmacyId();
        copy(m, in);
        Medication saved = repo.save(m);
        log.info("Acompanhamento de medicamento criado. pharmacyId={} medicationId={}", user.pharmacyId(), saved.id);
        return saved;
    }

    @PutMapping("/{id}")
    public Medication update(@PathVariable String id, @Valid @RequestBody Medication in,
                             @AuthenticationPrincipal AuthenticatedUser user) {
        Medication m = repo.findByIdAndPharmacyId(id, user.pharmacyId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        copy(m, in);
        Medication saved = repo.save(m);
        log.info("Acompanhamento de medicamento atualizado. pharmacyId={} medicationId={}", user.pharmacyId(), saved.id);
        return saved;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        Medication m = repo.findByIdAndPharmacyId(id, user.pharmacyId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        repo.delete(m);
        log.info("Acompanhamento de medicamento removido. pharmacyId={} medicationId={}", user.pharmacyId(), id);
        return ResponseEntity.noContent().build();
    }

    private static void copy(Medication to, Medication from) {
        to.copyEditableFieldsFrom(from);
    }
}
