package br.com.redenova.recompra;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.Valid;
import java.util.List;

public record ClientRequest(
    @NotBlank String name,
    String phone,
    String cpf,
    String notes,
    List<@Valid MedicationAssignment> medications
) {}
