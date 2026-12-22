package br.com.redenova.recompra;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record MedicationAssignment(
    @NotBlank String catalogId,
    @DecimalMin("0.25") double perDay,
    @DecimalMin("0") double stock,
    @Min(1) int alertDays
) {}
