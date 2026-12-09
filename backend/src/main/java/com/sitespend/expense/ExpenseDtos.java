package com.sitespend.expense;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    public record SubmitExpenseRequest(
            @NotBlank @Size(max = 255) String description,
            @NotNull ExpenseCategory category,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @Size(max = 160) String vendor,
            LocalDate expenseDate,
            @Size(max = 255) String receiptKey) {

        public SubmitExpenseRequest(String description, ExpenseCategory category, BigDecimal amount) {
            this(description, category, amount, null, null, null);
        }
    }

    public record RejectRequest(@NotBlank @Size(max = 255) String note) {
    }

    public record ExpenseView(
            Long id,
            Long projectId,
            String projectName,
            String description,
            String vendor,
            ExpenseCategory category,
            BigDecimal amount,
            LocalDate expenseDate,
            ExpenseStatus status,
            Long submittedById,
            String submittedBy,
            String reviewedBy,
            String reviewNote,
            boolean hasReceipt,
            String aiFlagLevel,
            String aiFlagReason,
            Instant createdAt,
            Instant reviewedAt) {

        public static ExpenseView of(Expense e) {
            return new ExpenseView(e.getId(), e.getProject().getId(), e.getProject().getName(), e.getDescription(),
                    e.getVendor(), e.getCategory(), e.getAmount(), e.getExpenseDate(), e.getStatus(),
                    e.getSubmittedBy().getId(), e.getSubmittedBy().getFullName(),
                    e.getReviewedBy() == null ? null : e.getReviewedBy().getFullName(), e.getReviewNote(),
                    e.getReceiptKey() != null, e.getAiFlagLevel(), e.getAiFlagReason(), e.getCreatedAt(),
                    e.getReviewedAt());
        }
    }

    public record ReceiptLink(String url) {
    }

    /** Published after an expense is saved so the AI review runs outside the request. */
    public record ExpenseSubmitted(Long expenseId, Long companyId) {
    }
}
