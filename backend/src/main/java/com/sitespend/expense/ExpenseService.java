package com.sitespend.expense;

import com.sitespend.auth.AuthUser;
import com.sitespend.common.BusinessRuleException;
import com.sitespend.common.NotFoundException;
import com.sitespend.expense.ExpenseDtos.ExpenseView;
import com.sitespend.expense.ExpenseDtos.SubmitExpenseRequest;
import com.sitespend.project.Project;
import com.sitespend.project.ProjectRepository;
import com.sitespend.user.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExpenseService {

    private final ExpenseRepository expenses;
    private final ProjectRepository projects;
    private final UserRepository users;

    public ExpenseService(ExpenseRepository expenses, ProjectRepository projects, UserRepository users) {
        this.expenses = expenses;
        this.projects = projects;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<ExpenseView> forProject(Long projectId) {
        requireProject(projectId);
        return expenses.findByProjectIdOrderByCreatedAtDesc(projectId).stream().map(ExpenseView::of).toList();
    }

    @Transactional(readOnly = true)
    public List<ExpenseView> pending() {
        return expenses.findByStatusOrderByCreatedAtAsc(ExpenseStatus.PENDING).stream().map(ExpenseView::of).toList();
    }

    @Transactional
    public ExpenseView submit(Long projectId, SubmitExpenseRequest request, AuthUser caller) {
        Project project = requireProject(projectId);
        Expense expense = new Expense(project, users.getReferenceById(caller.id()), request.description().trim(),
                request.category(), request.amount());
        return ExpenseView.of(expenses.save(expense));
    }

    /**
     * Approves a pending expense. The project row is locked first, so the budget check and the approval
     * happen atomically even when two reviewers act at once.
     */
    @Transactional
    public ExpenseView approve(Long expenseId, AuthUser reviewer) {
        Expense expense = requireExpense(expenseId);
        requirePending(expense);
        Project project = projects.findByIdForUpdate(expense.getProject().getId())
                .orElseThrow(() -> new NotFoundException("Project not found"));

        BigDecimal approved = expenses.sumAmount(project.getId(), ExpenseStatus.APPROVED);
        BigDecimal afterApproval = approved.add(expense.getAmount());
        if (afterApproval.compareTo(project.getBudget()) > 0) {
            BigDecimal over = afterApproval.subtract(project.getBudget());
            throw new BusinessRuleException("Approving this expense would exceed the project budget by "
                    + over.toPlainString());
        }
        expense.approve(users.getReferenceById(reviewer.id()));
        return ExpenseView.of(expense);
    }

    @Transactional
    public ExpenseView reject(Long expenseId, String note, AuthUser reviewer) {
        Expense expense = requireExpense(expenseId);
        requirePending(expense);
        expense.reject(users.getReferenceById(reviewer.id()), note.trim());
        return ExpenseView.of(expense);
    }

    private void requirePending(Expense expense) {
        if (expense.getStatus() != ExpenseStatus.PENDING) {
            throw new BusinessRuleException("Expense " + expense.getId() + " was already "
                    + expense.getStatus().name().toLowerCase());
        }
    }

    private Project requireProject(Long id) {
        return projects.findById(id).orElseThrow(() -> new NotFoundException("Project " + id + " not found"));
    }

    private Expense requireExpense(Long id) {
        return expenses.findById(id).orElseThrow(() -> new NotFoundException("Expense " + id + " not found"));
    }
}
