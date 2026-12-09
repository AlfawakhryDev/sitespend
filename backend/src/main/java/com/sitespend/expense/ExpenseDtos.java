package com.sitespend.expense;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    public record SubmitExpenseRequest(
            @NotBlank @Size(max = 255) String description,
            @NotNull ExpenseCategory category,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount) {
    }

    public record RejectRequest(@NotBlank @Size(max = 255) String note) {
    }

    public record ExpenseView(
            Long id,
            Long projectId,
            String projectName,
            String description,
            ExpenseCategory category,
            BigDecimal amount,
            ExpenseStatus status,
            String submittedBy,
            String reviewedBy,
            String reviewNote,
            Instant createdAt,
            Instant reviewedAt) {

        static ExpenseView of(Expense e) {
            return new ExpenseView(e.getId(), e.getProject().getId(), e.getProject().getName(), e.getDescription(),
                    e.getCategory(), e.getAmount(), e.getStatus(), e.getSubmittedBy().getFullName(),
                    e.getReviewedBy() == null ? null : e.getReviewedBy().getFullName(), e.getReviewNote(),
                    e.getCreatedAt(), e.getReviewedAt());
        }
    }
}
