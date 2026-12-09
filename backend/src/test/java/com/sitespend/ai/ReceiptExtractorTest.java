package com.sitespend.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.sitespend.ai.AiDtos.ExtractedReceipt;
import com.sitespend.expense.ExpenseCategory;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReceiptExtractorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    @Test
    void parsesJsonWrappedInProse() {
        ExtractedReceipt r = ReceiptExtractor.parse("```json\n{\"vendor\":\"Suez Cement\",\"amount\":5400,"
                + "\"date\":\"2026-12-01\",\"category\":\"MATERIALS\",\"description\":\"Cement 40t\"}\n```", TODAY);
        assertEquals("Suez Cement", r.vendor());
        assertEquals(new BigDecimal("5400.00"), r.amount());
        assertEquals(LocalDate.of(2026, 12, 1), r.date());
        assertEquals(ExpenseCategory.MATERIALS, r.category());
    }

    @Test
    void dropsInvalidValuesInsteadOfTrustingThem() {
        ExtractedReceipt r = ReceiptExtractor.parse("{\"vendor\":null,\"amount\":-20,\"date\":\"31/12/2026\","
                + "\"category\":\"BRIBES\"}", TODAY);
        assertNull(r.vendor());
        assertNull(r.amount());
        assertNull(r.date());
        assertEquals(ExpenseCategory.OTHER, r.category());
    }

    @Test
    void handlesNonJsonReplies() {
        ExtractedReceipt r = ReceiptExtractor.parse("I can't read this image.", TODAY);
        assertNull(r.amount());
        assertEquals(ExpenseCategory.OTHER, r.category());
    }
}
