package hr.osobnefinancije.transaction;

import hr.osobnefinancije.persistence.CategoryEntity;
import hr.osobnefinancije.persistence.CategoryRepository;
import hr.osobnefinancije.persistence.TransactionEntity;
import hr.osobnefinancije.persistence.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TransactionService {

    private static final String DEFAULT_CURRENCY = "EUR";

    private final TransactionRepository transactions;
    private final CategoryRepository categories;
    private final Clock clock;

    public TransactionService(
            TransactionRepository transactions,
            CategoryRepository categories,
            Clock clock) {
        this.transactions = transactions;
        this.categories = categories;
        this.clock = clock;
    }

    @Transactional
    public TransactionResponse create(Integer userId, TransactionRequest request) {
        CategoryEntity category = requireCategory(userId, request.categoryId());
        TransactionEntity transaction = new TransactionEntity(
                userId,
                category.getId(),
                request.amount(),
                resolveCurrency(request.currency()),
                request.transactionDate(),
                request.description(),
                OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        return toResponse(transactions.save(transaction), category);
    }

    @Transactional(readOnly = true)
    public TransactionResponse get(Integer userId, Integer transactionId) {
        TransactionEntity transaction = requireTransaction(userId, transactionId);
        return toResponse(transaction, requireCategory(userId, transaction.getCategoryId()));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> list(
            Integer userId,
            LocalDate startDate,
            LocalDate endDate,
            Integer categoryId) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new InvalidTransactionException("Start date must not be after end date");
        }
        if (categoryId != null && categoryId <= 0) {
            throw new InvalidTransactionException("Category ID must be positive");
        }
        if (categoryId != null) {
            requireCategory(userId, categoryId);
        }

        List<TransactionEntity> results =
                transactions.findForUser(userId, startDate, endDate, categoryId);
        if (results.isEmpty()) {
            return List.of();
        }

        List<Integer> categoryIds = results.stream()
                .map(TransactionEntity::getCategoryId)
                .distinct()
                .toList();
        Map<Integer, CategoryEntity> categoriesById = categories
                .findAllByUserIdAndIdIn(userId, categoryIds)
                .stream()
                .collect(Collectors.toMap(CategoryEntity::getId, Function.identity()));

        return results.stream()
                .map(transaction -> toResponse(
                        transaction,
                        categoriesById.get(transaction.getCategoryId())))
                .toList();
    }

    @Transactional
    public TransactionResponse update(Integer userId, Integer transactionId, TransactionRequest request) {
        TransactionEntity transaction = requireTransaction(userId, transactionId);
        CategoryEntity category = requireCategory(userId, request.categoryId());
        transaction.update(
                category.getId(),
                request.amount(),
                resolveCurrency(request.currency()),
                request.transactionDate(),
                request.description());
        return toResponse(transactions.save(transaction), category);
    }

    @Transactional
    public void delete(Integer userId, Integer transactionId) {
        transactions.delete(requireTransaction(userId, transactionId));
    }

    private CategoryEntity requireCategory(Integer userId, Integer categoryId) {
        return categories.findByIdAndUserId(categoryId, userId)
                .orElseThrow(CategoryNotFoundException::new);
    }

    private TransactionEntity requireTransaction(Integer userId, Integer transactionId) {
        return transactions.findByIdAndUserId(transactionId, userId)
                .orElseThrow(TransactionNotFoundException::new);
    }

    private static String resolveCurrency(String currencyCode) {
        String resolved = currencyCode == null ? DEFAULT_CURRENCY : currencyCode;
        try {
            Currency.getInstance(resolved);
        } catch (IllegalArgumentException exception) {
            throw new InvalidTransactionException("Currency must be a valid ISO 4217 code");
        }
        return resolved;
    }

    private static TransactionResponse toResponse(TransactionEntity transaction, CategoryEntity category) {
        if (category == null) {
            throw new IllegalStateException("Transaction references a missing category");
        }
        return new TransactionResponse(
                transaction.getId(),
                transaction.getAmount(),
                category.getType(),
                transaction.getCurrency(),
                category.getId(),
                category.getName(),
                transaction.getTransactionDate(),
                transaction.getDescription(),
                transaction.getCreatedAt());
    }

    public static class TransactionNotFoundException extends RuntimeException {
    }

    public static class CategoryNotFoundException extends RuntimeException {
    }

    public static class InvalidTransactionException extends RuntimeException {
        public InvalidTransactionException(String message) {
            super(message);
        }
    }

    public static class InvalidUserIdentityException extends RuntimeException {
    }
}
