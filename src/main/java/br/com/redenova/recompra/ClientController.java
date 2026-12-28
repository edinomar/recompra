package br.com.redenova.recompra;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/clients")
public class ClientController {
    private static final Logger log = LoggerFactory.getLogger(ClientController.class);
    private final ClientRepository repo;
    private final MedicationRepository medications;
    private final MedicationCatalogRepository catalog;
    private final ZoneId zone;

    public ClientController(ClientRepository repo, MedicationRepository medications, MedicationCatalogRepository catalog,
                            @Value("${recompra.timezone}") String timezone) {
        this.repo = repo;
        this.medications = medications;
        this.catalog = catalog;
        this.zone = ZoneId.of(timezone);
    }

    @GetMapping
    public List<Client> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return repo.findAllByPharmacyIdOrderByNameAsc(user.pharmacyId());
    }

    @PostMapping
    @Transactional
    public Client create(@Valid @RequestBody ClientRequest in, @AuthenticationPrincipal AuthenticatedUser user) {
        Client c = new Client();
        c.pharmacyId = user.pharmacyId();
        copy(c, in);
        repo.save(c);
        associateMedications(c, in.medications());
        log.info("Cliente cadastrado. pharmacyId={} clientId={} linkedMedications={}", c.pharmacyId, c.id, c.medications.size());
        return c;
    }

    @PutMapping("/{id}")
    @Transactional
    public Client update(@PathVariable String id, @Valid @RequestBody ClientRequest in,
                         @AuthenticationPrincipal AuthenticatedUser user) {
        Client c = repo.findByIdAndPharmacyId(id, user.pharmacyId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        copy(c, in);
        associateMedications(c, in.medications());
        log.info("Cliente atualizado. pharmacyId={} clientId={} linkedMedications={}", c.pharmacyId, c.id, c.medications.size());
        return repo.save(c);
    }

    @PostMapping("/{id}/medications")
    @Transactional
    public Medication associateMedication(@PathVariable String id, @Valid @RequestBody MedicationAssignment assignment,
                                          @AuthenticationPrincipal AuthenticatedUser user) {
        Client client = repo.findByIdAndPharmacyId(id, user.pharmacyId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Medication medication = addMedication(client, assignment);
        repo.save(client);
        log.info("Medicamento vinculado ao cliente. pharmacyId={} clientId={} medicationId={}", user.pharmacyId(), client.id, medication.id);
        return medication;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @AuthenticationPrincipal AuthenticatedUser user) {
        Client client = repo.findByIdAndPharmacyId(id, user.pharmacyId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        repo.delete(client);
        log.info("Cliente removido. pharmacyId={} clientId={}", user.pharmacyId(), id);
        return ResponseEntity.noContent().build();
    }

    private void associateMedications(Client client, List<MedicationAssignment> assignments) {
        if (assignments == null || assignments.isEmpty()) return;
        Set<String> uniqueIds = new HashSet<>();
        for (MedicationAssignment assignment : assignments) {
            if (!uniqueIds.add(assignment.catalogId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Medicamento selecionado mais de uma vez");
            }
            addMedication(client, assignment);
        }
    }

    private Medication addMedication(Client client, MedicationAssignment assignment) {
        if (client.medications.stream().anyMatch(m -> assignment.catalogId().equals(m.catalogItemId))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Medicamento jÃ¡ vinculado a este cliente");
        }
        MedicationCatalogItem item = catalog.findByIdAndPharmacyId(assignment.catalogId(), client.pharmacyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Medicamento nÃ£o encontrado no catÃ¡logo"));
        Medication medication = new Medication();
        medication.pharmacyId = client.pharmacyId;
        medication.catalogItemId = item.id;
        medication.name = item.name;
        medication.dose = item.dose;
        medication.perDay = assignment.perDay();
        medication.boxQty = item.boxQty;
        medication.stock = assignment.stock();
        medication.stockDate = LocalDate.now(zone);
        medication.alertDays = assignment.alertDays();
        medication.price = item.price;
        medications.save(medication);
        client.medications.add(medication);
        return medication;
    }

    private static void copy(Client to, ClientRequest from) {
        to.name = from.name().trim();
        to.phone = from.phone();
        to.cpf = from.cpf();
        to.notes = from.notes();
    }
}
