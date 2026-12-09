package com.sitespend.ai;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only way the app reaches the model. Enforces the global monthly spend cap and a per-company
 * daily call limit before every call, and meters the token cost of every call after it.
 */
@Service
public class AiGateway {

    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);

    private final AiClient client;
    private final AiUsageRepository usage;
    private final BigDecimal monthlyCapUsd;
    private final int companyDailyCalls;
    private final BigDecimal inputUsdPerMillion;
    private final BigDecimal outputUsdPerMillion;

    public AiGateway(AiClient client, AiUsageRepository usage,
                     @Value("${app.ai.monthly-cap-usd}") BigDecimal monthlyCapUsd,
                     @Value("${app.ai.company-daily-calls}") int companyDailyCalls,
                     @Value("${app.ai.input-usd-per-million-tokens}") BigDecimal inputUsdPerMillion,
                     @Value("${app.ai.output-usd-per-million-tokens}") BigDecimal outputUsdPerMillion) {
        this.client = client;
        this.usage = usage;
        this.monthlyCapUsd = monthlyCapUsd;
        this.companyDailyCalls = companyDailyCalls;
        this.inputUsdPerMillion = inputUsdPerMillion;
        this.outputUsdPerMillion = outputUsdPerMillion;
    }

    /** Not transactional on purpose: no database connection is held while the model is thinking. */
    public AiResponse call(String feature, Long companyId, AiRequest request) {
        if (monthSpend().compareTo(monthlyCapUsd) >= 0) {
            throw new AiUnavailableException("AI features are paused for the rest of the month (budget reached).");
        }
        if (usage.countByCompanyIdAndCreatedAtGreaterThanEqual(companyId, startOfToday()) >= companyDailyCalls) {
            throw new AiUnavailableException("Your company has used today's AI allowance. It resets at midnight UTC.");
        }
        AiResponse response = client.complete(request);
        usage.save(new AiUsage(companyId, feature, response.inputTokens(), response.outputTokens(), cost(response)));
        return response;
    }

    @Transactional(readOnly = true)
    public Status status(Long companyId) {
        return new Status(monthSpend().setScale(2, RoundingMode.HALF_UP), monthlyCapUsd,
                usage.countByCompanyIdAndCreatedAtGreaterThanEqual(companyId, startOfToday()), companyDailyCalls);
    }

    public record Status(BigDecimal monthSpentUsd, BigDecimal monthCapUsd, long companyCallsToday,
                         int companyDailyLimit) {
    }

    private BigDecimal monthSpend() {
        Instant monthStart = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return usage.sumCostSince(monthStart);
    }

    private static Instant startOfToday() {
        return LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private BigDecimal cost(AiResponse r) {
        return inputUsdPerMillion.multiply(BigDecimal.valueOf(r.inputTokens()))
                .add(outputUsdPerMillion.multiply(BigDecimal.valueOf(r.outputTokens())))
                .divide(MILLION, 6, RoundingMode.HALF_UP);
    }
}
