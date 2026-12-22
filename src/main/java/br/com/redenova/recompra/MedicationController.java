package br.com.redenova.recompra;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/medications")
public class MedicationController {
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
        return repo.save(m);
    }

    @PutMapping("/{id}")
    public Medication update(@PathVariable String id, @Valid @RequestBody Medication in,
                             @AuthenticationPrincipal AuthenticatedUser user) {
        Medication m = repo.findByIdAndPharmacyId(id, user.pharmacyId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        copy(m, in);
        return repo.save(m);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        Medication m = repo.findByIdAndPharmacyId(id, user.pharmacyId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        repo.delete(m);
        return ResponseEntity.noContent().build();
    }

    private static void copy(Medication to, Medication from) {
        to.copyEditableFieldsFrom(from);
    }
}
