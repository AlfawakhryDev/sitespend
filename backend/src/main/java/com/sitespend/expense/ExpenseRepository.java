package com.sitespend.expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findByProjectIdOrderByExpenseDateDescIdDesc(Long projectId);

    List<Expense> findByProjectCompanyIdAndStatusOrderByCreatedAtAsc(Long companyId, ExpenseStatus status);

    List<Expense> findByProjectCompanyIdOrderByExpenseDateDescIdDesc(Long companyId, Pageable page);

    List<Expense> findByProjectCompanyIdAndExpenseDateGreaterThanEqual(Long companyId, LocalDate since);

    Optional<Expense> findByIdAndProjectCompanyId(Long id, Long companyId);

    List<Expense> findByProjectIdAndAmountAndExpenseDateBetweenAndIdNot(Long projectId, BigDecimal amount,
                                                                       LocalDate from, LocalDate to, Long id);

    @Query("select sum(e.amount) from Expense e where e.project.id = :projectId and e.status = :status")
    BigDecimal sumAmountOrNull(@Param("projectId") Long projectId, @Param("status") ExpenseStatus status);

    @Query("select sum(e.amount) from Expense e where e.project.id = :projectId and e.status = :status "
            + "and e.expenseDate >= :since")
    BigDecimal sumSinceOrNull(@Param("projectId") Long projectId, @Param("status") ExpenseStatus status,
                              @Param("since") LocalDate since);

    default BigDecimal sumAmount(Long projectId, ExpenseStatus status) {
        BigDecimal total = sumAmountOrNull(projectId, status);
        return total == null ? BigDecimal.ZERO : total;
    }

    default BigDecimal sumApprovedSince(Long projectId, LocalDate since) {
        BigDecimal total = sumSinceOrNull(projectId, ExpenseStatus.APPROVED, since);
        return total == null ? BigDecimal.ZERO : total;
    }
}
