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
@RequestMapping("/api/medication-catalog")
public class MedicationCatalogController {
    private static final Logger log = LoggerFactory.getLogger(MedicationCatalogController.class);
    private final MedicationCatalogRepository repo;

    public MedicationCatalogController(MedicationCatalogRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public List<MedicationCatalogItem> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return repo.findAllByPharmacyIdOrderByNameAsc(user.pharmacyId());
    }

    @PostMapping
    public MedicationCatalogItem create(@Valid @RequestBody MedicationCatalogItem in,
                                        @AuthenticationPrincipal AuthenticatedUser user) {
        MedicationCatalogItem item = new MedicationCatalogItem();
        item.pharmacyId = user.pharmacyId();
        item.copyEditableFieldsFrom(in);
        MedicationCatalogItem saved = repo.save(item);
        log.info("Item de catálogo criado. pharmacyId={} catalogItemId={}", user.pharmacyId(), saved.id);
        return saved;
    }

    @PutMapping("/{id}")
    public MedicationCatalogItem update(@PathVariable String id, @Valid @RequestBody MedicationCatalogItem in,
                                        @AuthenticationPrincipal AuthenticatedUser user) {
        MedicationCatalogItem item = repo.findByIdAndPharmacyId(id, user.pharmacyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        item.copyEditableFieldsFrom(in);
        MedicationCatalogItem saved = repo.save(item);
        log.info("Item de catálogo atualizado. pharmacyId={} catalogItemId={}", user.pharmacyId(), saved.id);
        return saved;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        MedicationCatalogItem item = repo.findByIdAndPharmacyId(id, user.pharmacyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        repo.delete(item);
        log.info("Item de catálogo removido. pharmacyId={} catalogItemId={}", user.pharmacyId(), id);
        return ResponseEntity.noContent().build();
    }
}
