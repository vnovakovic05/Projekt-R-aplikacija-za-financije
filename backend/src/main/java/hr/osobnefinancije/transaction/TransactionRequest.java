package hr.osobnefinancije.transaction;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionRequest(
        @NotNull
        @DecimalMin(value = "0.00", inclusive = false)
        @Digits(integer = 10, fraction = 2)
        BigDecimal amount,
        @NotNull
        @Positive
        Integer categoryId,
        @NotNull
        LocalDate transactionDate,
        @Pattern(regexp = "[A-Z]{3}")
        String currency,
        String description) {
}
