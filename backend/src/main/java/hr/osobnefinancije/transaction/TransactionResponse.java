package hr.osobnefinancije.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record TransactionResponse(
        Integer id,
        BigDecimal amount,
        String type,
        String currency,
        Integer categoryId,
        String categoryName,
        LocalDate transactionDate,
        String description,
        OffsetDateTime createdAt) {
}
