package com.sitespend.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sitespend.auth.AuthUser;
import com.sitespend.expense.Expense;
import com.sitespend.expense.ExpenseRepository;
import com.sitespend.project.ProjectDtos.ProjectSummary;
import com.sitespend.project.ProjectRepository;
import com.sitespend.project.ProjectService;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only snapshot of one company's data, built in its own transaction before any model call starts. */
@Service
public class SpendSnapshot {

    private final ProjectRepository projects;
    private final ProjectService projectService;
    private final ExpenseRepository expenses;
    private final ObjectMapper mapper;

    public SpendSnapshot(ProjectRepository projects, ProjectService projectService, ExpenseRepository expenses,
                         ObjectMapper mapper) {
        this.projects = projects;
        this.projectService = projectService;
        this.expenses = expenses;
        this.mapper = mapper;
    }

    /** Compact JSON of the caller's company: project positions, monthly and category totals, recent expenses. */
    @Transactional(readOnly = true)
    public String build(AuthUser caller) {
        List<ProjectSummary> summaries = projects.findByCompanyIdOrderByCreatedAtDesc(caller.companyId()).stream()
                .map(projectService::summarize).toList();
        LocalDate since = LocalDate.now(ZoneOffset.UTC).minusMonths(6).withDayOfMonth(1);
        List<Expense> recent = expenses.findByProjectCompanyIdAndExpenseDateGreaterThanEqual(caller.companyId(), since)
                .stream().sorted(Comparator.comparing(Expense::getExpenseDate).reversed()).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("today", LocalDate.now(ZoneOffset.UTC).toString());
        data.put("projects", summaries);
        data.put("expenses", recent.stream().limit(150).map(e -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", e.getId());
            row.put("date", e.getExpenseDate().toString());
            row.put("project", e.getProject().getName());
            row.put("vendor", e.getVendor());
            row.put("category", e.getCategory().name());
            row.put("amount", e.getAmount());
            row.put("status", e.getStatus().name());
            row.put("description", e.getDescription());
            row.put("submittedBy", e.getSubmittedBy().getFullName());
            return row;
        }).toList());
        data.put("expensesIncluded", Math.min(recent.size(), 150));
        data.put("expensesInLast6Months", recent.size());
        try {
            return mapper.writeValueAsString(data);
        } catch (Exception e) {
            throw new IllegalStateException("Could not build AI context", e);
        }
    }
}
