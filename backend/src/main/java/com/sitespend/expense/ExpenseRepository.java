package com.sitespend.expense;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findByProjectIdOrderByCreatedAtDesc(Long projectId);

    List<Expense> findByStatusOrderByCreatedAtAsc(ExpenseStatus status);

    @Query("select sum(e.amount) from Expense e where e.project.id = :projectId and e.status = :status")
    BigDecimal sumAmountOrNull(@Param("projectId") Long projectId, @Param("status") ExpenseStatus status);

    default BigDecimal sumAmount(Long projectId, ExpenseStatus status) {
        BigDecimal total = sumAmountOrNull(projectId, status);
        return total == null ? BigDecimal.ZERO : total;
    }
}
