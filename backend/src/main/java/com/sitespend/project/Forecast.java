package com.sitespend.project;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Budget run-out forecast from the last 30 days of approved spend. Deliberately plain arithmetic:
 * numbers a finance lead can check by hand, which the AI layer then explains in words.
 */
public record Forecast(Risk risk, BigDecimal burnPerDay, Integer daysLeft, LocalDate runOutDate) {

    public enum Risk { OK, WATCH, HIGH, OVER }

    static final int WINDOW_DAYS = 30;

    public static Forecast of(BigDecimal budget, BigDecimal approved, BigDecimal pending,
                              BigDecimal approvedLastWindow, LocalDate today) {
        BigDecimal remaining = budget.subtract(approved);
        BigDecimal burn = approvedLastWindow.divide(BigDecimal.valueOf(WINDOW_DAYS), 2, RoundingMode.HALF_UP);

        if (remaining.signum() <= 0 || approved.add(pending).compareTo(budget) > 0) {
            return new Forecast(Risk.OVER, burn, remaining.signum() <= 0 ? 0 : null, null);
        }
        if (burn.signum() == 0) {
            return new Forecast(Risk.OK, burn, null, null);
        }
        int days = remaining.divide(burn, 0, RoundingMode.DOWN).intValue();
        Risk risk = days < 30 ? Risk.HIGH : days < 60 ? Risk.WATCH : Risk.OK;
        return new Forecast(risk, burn, days, today.plusDays(days));
    }
}
