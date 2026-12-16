package hr.osobnefinancije.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<TransactionEntity, Integer> {

    boolean existsByRecurringRuleIdAndOccurrenceDate(Integer recurringRuleId, LocalDate occurrenceDate);

    Optional<TransactionEntity> findByIdAndUserId(Integer id, Integer userId);

    @Query("""
            select transaction from TransactionEntity transaction
            where transaction.userId = :userId
              and (:startDate is null or transaction.transactionDate >= :startDate)
              and (:endDate is null or transaction.transactionDate <= :endDate)
              and (:categoryId is null or transaction.categoryId = :categoryId)
            order by transaction.transactionDate desc, transaction.id desc
            """)
    List<TransactionEntity> findForUser(
            @Param("userId") Integer userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("categoryId") Integer categoryId);
}
