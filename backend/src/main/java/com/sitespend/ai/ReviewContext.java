package com.sitespend.ai;

import com.sitespend.expense.Expense;
import com.sitespend.expense.ExpenseRepository;
import com.sitespend.expense.ExpenseStatus;
import com.sitespend.project.ProjectDtos.ProjectSummary;
import com.sitespend.project.ProjectService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Database side of the expense review, kept in short transactions around the model call. */
@Component
public class ReviewContext {

    public record Prompt(String text) {
    }

    private final ExpenseRepository expenses;
    private final ProjectService projects;

    public ReviewContext(ExpenseRepository expenses, ProjectService projects) {
        this.expenses = expenses;
        this.projects = projects;
    }

    @Transactional(readOnly = true)
    public Prompt build(Long expenseId) {
        Expense e = expenses.findById(expenseId).orElse(null);
        if (e == null || e.getStatus() != ExpenseStatus.PENDING || e.getAiFlagLevel() != null) {
            return null;
        }
        ProjectSummary project = projects.summarize(e.getProject());
        List<Expense> history = expenses.findByProjectIdOrderByExpenseDateDescIdDesc(e.getProject().getId()).stream()
                .filter(x -> !x.getId().equals(e.getId()) && x.getStatus() != ExpenseStatus.REJECTED)
                .limit(60)
                .toList();
        Map<String, BigDecimal> avgByCategory = history.stream().collect(Collectors.groupingBy(
                x -> x.getCategory().name(),
                Collectors.collectingAndThen(Collectors.toList(), list -> list.stream()
                        .map(Expense::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(list.size()), 2, RoundingMode.HALF_UP))));
        String text = "<expense>{\"description\":" + quote(e.getDescription())
                + ",\"vendor\":" + quote(e.getVendor())
                + ",\"category\":\"" + e.getCategory().name() + "\""
                + ",\"amount\":" + e.getAmount().toPlainString()
                + ",\"date\":\"" + e.getExpenseDate() + "\"}</expense>\n"
                + "<history>{\"projectBudget\":" + project.budget().toPlainString()
                + ",\"approved\":" + project.approved().toPlainString()
                + ",\"pending\":" + project.pending().toPlainString()
                + ",\"averageAmountByCategory\":" + avgByCategory
                + ",\"previousExpenses\":" + history.size() + "}</history>";
        return new Prompt(text);
    }

    @Transactional
    public void saveFlag(Long expenseId, String level, String reason) {
        expenses.findById(expenseId)
                .filter(x -> x.getStatus() == ExpenseStatus.PENDING && x.getAiFlagLevel() == null)
                .ifPresent(x -> x.flag(level, reason));
    }

    private static String quote(String s) {
        if (s == null) {
            return "null";
        }
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\"";
    }
}
