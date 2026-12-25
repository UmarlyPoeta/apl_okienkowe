package com.patryk.dto;

import java.time.Year;

import com.patryk.model.Laptop;
import com.patryk.model.LaptopCondition;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Ciało żądań POST i PUT /api/laptop.
 * Typy obiektowe (Integer, a nie int), żeby brak pola w JSON-ie był nullem, a nie zerem.
 */
public record LaptopRequest(
        @NotNull Long branchId,
        @NotBlank @Size(max = Laptop.MAX_TEXT_LENGTH) String model,
        @NotBlank @Size(max = Laptop.MAX_TEXT_LENGTH) String brand,
        @NotNull LaptopCondition condition,
        @NotNull @Min(1990) Integer year,
        @NotNull @PositiveOrZero(message = "cena nie może być ujemna") @Max(1_000_000) Double price,
        @NotNull @Positive Integer ramGb,
        @NotNull @Min(0) @Max(100) Integer batteryHealth
) {
    /** Bieżący rok nie jest stałą, więc nie da się go wpisać w @Max. */
    @AssertTrue(message = "rok produkcji nie może być z przyszłości")
    public boolean isYearNotInFuture() {
        return year == null || year <= Year.now().getValue();
    }
}
