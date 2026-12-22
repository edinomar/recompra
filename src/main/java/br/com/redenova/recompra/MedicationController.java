package br.com.redenova.recompra;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    public List<Medication> list() {
        return repo.findAll(Sort.by("name"));
    }

    @PostMapping
    public Medication create(@Valid @RequestBody Medication in) {
        Medication m = new Medication();
        copy(m, in);
        return repo.save(m);
    }

    @PutMapping("/{id}")
    public Medication update(@PathVariable String id, @Valid @RequestBody Medication in) {
        Medication m = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        copy(m, in);
        return repo.save(m);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        repo.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private static void copy(Medication to, Medication from) {
        to.copyEditableFieldsFrom(from);
    }
}
