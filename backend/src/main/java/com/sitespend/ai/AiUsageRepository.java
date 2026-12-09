package com.sitespend.ai;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiUsageRepository extends JpaRepository<AiUsage, Long> {

    @Query("select sum(u.costUsd) from AiUsage u where u.createdAt >= :since")
    BigDecimal sumCostSinceOrNull(@Param("since") Instant since);

    long countByCompanyIdAndCreatedAtGreaterThanEqual(Long companyId, Instant since);

    default BigDecimal sumCostSince(Instant since) {
        BigDecimal total = sumCostSinceOrNull(since);
        return total == null ? BigDecimal.ZERO : total;
    }
}
