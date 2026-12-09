package com.sitespend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.sitespend.project.Forecast;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ForecastTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    private static Forecast of(String budget, String approved, String pending, String last30) {
        return Forecast.of(new BigDecimal(budget), new BigDecimal(approved), new BigDecimal(pending),
                new BigDecimal(last30), TODAY);
    }

    @Test
    void projectsRunOutDateFromLastThirtyDaysOfSpend() {
        Forecast f = of("100000", "40000", "0", "30000"); // 1,000/day, 60,000 left
        assertEquals(new BigDecimal("1000.00"), f.burnPerDay());
        assertEquals(60, f.daysLeft());
        assertEquals(TODAY.plusDays(60), f.runOutDate());
        assertEquals(Forecast.Risk.OK, f.risk());
    }

    @Test
    void underThirtyDaysIsHighRisk() {
        assertEquals(Forecast.Risk.HIGH, of("100000", "80000", "0", "30000").risk());
    }

    @Test
    void underSixtyDaysIsWatch() {
        assertEquals(Forecast.Risk.WATCH, of("100000", "55000", "0", "30000").risk());
    }

    @Test
    void pendingSpendThatBreaksTheBudgetIsOver() {
        assertEquals(Forecast.Risk.OVER, of("1000", "900", "200", "0").risk());
    }

    @Test
    void noRecentSpendMeansNoRunOutDate() {
        Forecast f = of("1000", "100", "0", "0");
        assertEquals(Forecast.Risk.OK, f.risk());
        assertNull(f.runOutDate());
    }
}
