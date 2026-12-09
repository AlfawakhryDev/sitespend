package com.sitespend.dashboard;

import com.sitespend.auth.AuthUser;
import com.sitespend.expense.Expense;
import com.sitespend.expense.ExpenseDtos.ExpenseView;
import com.sitespend.expense.ExpenseRepository;
import com.sitespend.expense.ExpenseStatus;
import com.sitespend.project.Forecast;
import com.sitespend.project.ProjectDtos.ProjectSummary;
import com.sitespend.project.ProjectRepository;
import com.sitespend.project.ProjectService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    public record MonthTotal(String month, BigDecimal approved, BigDecimal pending) {
    }

    public record CategoryTotal(String category, BigDecimal amount) {
    }

    public record Dashboard(
            BigDecimal totalBudget,
            BigDecimal approved,
            BigDecimal pending,
            BigDecimal remaining,
            int projectCount,
            long projectsAtRisk,
            long pendingCount,
            long flaggedCount,
            List<MonthTotal> monthly,
            List<CategoryTotal> byCategory,
            List<ProjectSummary> projects,
            List<ExpenseView> recent) {
    }

    private final ProjectRepository projects;
    private final ProjectService projectService;
    private final ExpenseRepository expenses;

    public DashboardService(ProjectRepository projects, ProjectService projectService, ExpenseRepository expenses) {
        this.projects = projects;
        this.projectService = projectService;
        this.expenses = expenses;
    }

    @Transactional(readOnly = true)
    public Dashboard build(AuthUser caller) {
        List<ProjectSummary> summaries = projects.findByCompanyIdOrderByCreatedAtDesc(caller.companyId()).stream()
                .map(projectService::summarize).toList();
        BigDecimal budget = sum(summaries.stream().map(ProjectSummary::budget).toList());
        BigDecimal approved = sum(summaries.stream().map(ProjectSummary::approved).toList());
        BigDecimal pending = sum(summaries.stream().map(ProjectSummary::pending).toList());
        long atRisk = summaries.stream()
                .filter(p -> p.forecast().risk() == Forecast.Risk.HIGH || p.forecast().risk() == Forecast.Risk.OVER)
                .count();

        YearMonth current = YearMonth.now(ZoneOffset.UTC);
        LocalDate since = current.minusMonths(5).atDay(1);
        List<Expense> window = expenses.findByProjectCompanyIdAndExpenseDateGreaterThanEqual(caller.companyId(), since);

        Map<YearMonth, BigDecimal[]> months = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            months.put(current.minusMonths(i), new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
        }
        Map<String, BigDecimal> categories = new LinkedHashMap<>();
        long pendingCount = 0;
        long flagged = 0;
        for (Expense e : window) {
            BigDecimal[] totals = months.get(YearMonth.from(e.getExpenseDate()));
            if (e.getStatus() == ExpenseStatus.PENDING) {
                pendingCount++;
                if ("high".equals(e.getAiFlagLevel()) || "low".equals(e.getAiFlagLevel())) {
                    flagged++;
                }
            }
            if (totals == null || e.getStatus() == ExpenseStatus.REJECTED) {
                continue;
            }
            int slot = e.getStatus() == ExpenseStatus.APPROVED ? 0 : 1;
            totals[slot] = totals[slot].add(e.getAmount());
            if (e.getStatus() == ExpenseStatus.APPROVED) {
                categories.merge(e.getCategory().name(), e.getAmount(), BigDecimal::add);
            }
        }
        List<MonthTotal> monthly = new ArrayList<>();
        months.forEach((m, t) -> monthly.add(new MonthTotal(m.toString(), t[0], t[1])));
        List<CategoryTotal> byCategory = categories.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(en -> new CategoryTotal(en.getKey(), en.getValue())).toList();
        List<ExpenseView> recent = window.stream()
                .sorted(Comparator.comparing(Expense::getCreatedAt).reversed())
                .limit(6).map(ExpenseView::of).toList();

        return new Dashboard(budget, approved, pending, budget.subtract(approved), summaries.size(), atRisk,
                pendingCount, flagged, monthly, byCategory, summaries, recent);
    }

    private static BigDecimal sum(List<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
