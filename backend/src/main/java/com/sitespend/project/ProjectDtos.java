package com.sitespend.project;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public final class ProjectDtos {

    private ProjectDtos() {
    }

    public record CreateProjectRequest(
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Size(max = 160) String client,
            @Size(max = 160) String location,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal budget) {
    }

    /** A project with its budget position and run-out forecast. */
    public record ProjectSummary(
            Long id,
            String name,
            String client,
            String location,
            BigDecimal budget,
            BigDecimal approved,
            BigDecimal pending,
            BigDecimal remaining,
            Forecast forecast) {
    }
}
