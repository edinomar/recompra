package br.com.redenova.recompra;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/medication-catalog")
public class MedicationCatalogController {
    private final MedicationCatalogRepository repo;

    public MedicationCatalogController(MedicationCatalogRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public List<MedicationCatalogItem> list() {
        return repo.findAll(Sort.by("name"));
    }

    @PostMapping
    public MedicationCatalogItem create(@Valid @RequestBody MedicationCatalogItem in) {
        MedicationCatalogItem item = new MedicationCatalogItem();
        item.copyEditableFieldsFrom(in);
        return repo.save(item);
    }

    @PutMapping("/{id}")
    public MedicationCatalogItem update(@PathVariable String id, @Valid @RequestBody MedicationCatalogItem in) {
        MedicationCatalogItem item = repo.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        item.copyEditableFieldsFrom(in);
        return repo.save(item);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        repo.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
