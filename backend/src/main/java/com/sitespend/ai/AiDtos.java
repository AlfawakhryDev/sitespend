package com.sitespend.ai;

import com.sitespend.expense.ExpenseCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class AiDtos {

    private AiDtos() {
    }

    public record ExtractedReceipt(String vendor, BigDecimal amount, LocalDate date, ExpenseCategory category,
                                   String description) {
    }

    /** aiMessage explains why extraction is missing (paused, unreadable) so the form can still be filled by hand. */
    public record ReceiptUpload(String receiptKey, ExtractedReceipt extracted, String aiMessage) {
    }

    public record AskRequest(@NotBlank @Size(max = 500) String question) {
    }

    public record AskResponse(String answer) {
    }

    public record Insights(String summary, Instant generatedAt) {
    }
}
