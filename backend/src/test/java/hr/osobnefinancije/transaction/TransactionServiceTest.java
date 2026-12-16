package hr.osobnefinancije.transaction;

import hr.osobnefinancije.persistence.CategoryEntity;
import hr.osobnefinancije.persistence.CategoryRepository;
import hr.osobnefinancije.persistence.TransactionEntity;
import hr.osobnefinancije.persistence.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TransactionServiceTest {

    private static final Integer USER_ID = 42;
    private static final Integer CATEGORY_ID = 8;

    private TransactionRepository transactions;
    private CategoryRepository categories;
    private TransactionService service;

    @BeforeEach
    void setUp() {
        transactions = mock(TransactionRepository.class);
        categories = mock(CategoryRepository.class);
        service = new TransactionService(
                transactions,
                categories,
                Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void createDefaultsCurrencyAndDerivesTypeFromOwnedCategory() {
        CategoryEntity category = category(CATEGORY_ID, "Salary", "income");
        when(categories.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(transactions.save(any(TransactionEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransactionResponse response = service.create(USER_ID, new TransactionRequest(
                new BigDecimal("1250.00"),
                CATEGORY_ID,
                LocalDate.of(2026, 12, 1),
                null,
                "December salary"));

        assertEquals("income", response.type());
        assertEquals("EUR", response.currency());
        assertEquals("Salary", response.categoryName());
        verify(transactions).save(any(TransactionEntity.class));
    }

    @Test
    void listUsesOwnerAndAllProvidedFilters() {
        LocalDate startDate = LocalDate.of(2026, 12, 1);
        LocalDate endDate = LocalDate.of(2026, 12, 31);
        CategoryEntity category = category(CATEGORY_ID, "Food", "expense");
        TransactionEntity transaction = new TransactionEntity(
                USER_ID,
                CATEGORY_ID,
                new BigDecimal("42.50"),
                "EUR",
                LocalDate.of(2026, 12, 8),
                "Lunch",
                Instant.parse("2026-12-08T12:00:00Z").atOffset(ZoneOffset.UTC));
        when(categories.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(transactions.findForUser(USER_ID, startDate, endDate, CATEGORY_ID))
                .thenReturn(List.of(transaction));
        when(categories.findAllByUserIdAndIdIn(USER_ID, List.of(CATEGORY_ID)))
                .thenReturn(List.of(category));

        List<TransactionResponse> responses = service.list(USER_ID, startDate, endDate, CATEGORY_ID);

        assertEquals(1, responses.size());
        assertEquals("expense", responses.get(0).type());
        assertEquals(CATEGORY_ID, responses.get(0).categoryId());
        verify(transactions).findForUser(USER_ID, startDate, endDate, CATEGORY_ID);
    }

    @Test
    void rejectsReversedDateRangeBeforeQueryingRepository() {
        assertThrows(
                TransactionService.InvalidTransactionException.class,
                () -> service.list(USER_ID, LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 1), null));

        verify(transactions, never()).findForUser(any(), any(), any(), any());
    }

    @Test
    void doesNotAllowCategoryOwnedByAnotherUser() {
        when(categories.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(
                TransactionService.CategoryNotFoundException.class,
                () -> service.create(USER_ID, new TransactionRequest(
                        BigDecimal.ONE, CATEGORY_ID, LocalDate.now(), "EUR", null)));

        verify(transactions, never()).save(any());
    }

    @Test
    void doesNotReturnTransactionOwnedByAnotherUser() {
        when(transactions.findByIdAndUserId(15, USER_ID)).thenReturn(Optional.empty());

        assertThrows(
                TransactionService.TransactionNotFoundException.class,
                () -> service.get(USER_ID, 15));

        verify(categories, never()).findByIdAndUserId(any(), any());
    }

    @Test
    void rejectsUnknownCurrencyCodes() {
        CategoryEntity category = category(CATEGORY_ID, "Food", "expense");
        when(categories.findByIdAndUserId(CATEGORY_ID, USER_ID))
                .thenReturn(Optional.of(category));

        assertThrows(
                TransactionService.InvalidTransactionException.class,
                () -> service.create(USER_ID, new TransactionRequest(
                        BigDecimal.ONE, CATEGORY_ID, LocalDate.now(), "ZZZ", null)));

        verify(transactions, never()).save(any());
    }

    private static CategoryEntity category(Integer id, String name, String type) {
        CategoryEntity category = mock(CategoryEntity.class);
        when(category.getId()).thenReturn(id);
        when(category.getName()).thenReturn(name);
        when(category.getType()).thenReturn(type);
        return category;
    }
}
