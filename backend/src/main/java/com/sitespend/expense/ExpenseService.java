package com.sitespend.expense;

import com.sitespend.auth.AuthUser;
import com.sitespend.common.BusinessRuleException;
import com.sitespend.common.NotFoundException;
import com.sitespend.expense.ExpenseDtos.ExpenseSubmitted;
import com.sitespend.expense.ExpenseDtos.ExpenseView;
import com.sitespend.expense.ExpenseDtos.ReceiptLink;
import com.sitespend.expense.ExpenseDtos.SubmitExpenseRequest;
import com.sitespend.project.Project;
import com.sitespend.project.ProjectRepository;
import com.sitespend.receipt.ReceiptStore;
import com.sitespend.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExpenseService {

    private final ExpenseRepository expenses;
    private final ProjectRepository projects;
    private final UserRepository users;
    private final ReceiptStore receipts;
    private final ApplicationEventPublisher events;

    public ExpenseService(ExpenseRepository expenses, ProjectRepository projects, UserRepository users,
                          ReceiptStore receipts, ApplicationEventPublisher events) {
        this.expenses = expenses;
        this.projects = projects;
        this.users = users;
        this.receipts = receipts;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<ExpenseView> forProject(Long projectId, AuthUser caller) {
        requireProject(projectId, caller);
        return expenses.findByProjectIdOrderByExpenseDateDescIdDesc(projectId).stream().map(ExpenseView::of).toList();
    }

    @Transactional(readOnly = true)
    public List<ExpenseView> recent(AuthUser caller, ExpenseStatus status) {
        return expenses.findByProjectCompanyIdOrderByExpenseDateDescIdDesc(caller.companyId(), PageRequest.of(0, 500))
                .stream()
                .filter(e -> status == null || e.getStatus() == status)
                .map(ExpenseView::of)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ExpenseView> pending(AuthUser caller) {
        return expenses.findByProjectCompanyIdAndStatusOrderByCreatedAtAsc(caller.companyId(), ExpenseStatus.PENDING)
                .stream().map(ExpenseView::of).toList();
    }

    @Transactional
    public ExpenseView submit(Long projectId, SubmitExpenseRequest request, AuthUser caller) {
        Project project = requireProject(projectId, caller);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate date = request.expenseDate() == null ? today : request.expenseDate();
        if (date.isAfter(today.plusDays(1)) || date.isBefore(today.minusYears(2))) {
            throw new BusinessRuleException("Expense date must be within the last two years and not in the future");
        }
        String receiptKey = request.receiptKey();
        if (receiptKey != null && !receiptKey.isBlank()) {
            if (!receiptKey.startsWith(caller.companyId() + "/") || receiptKey.contains("..")) {
                throw new BusinessRuleException("Unknown receipt");
            }
        } else {
            receiptKey = null;
        }
        String vendor = request.vendor() == null || request.vendor().isBlank() ? null : request.vendor().trim();
        Expense expense = expenses.save(new Expense(project, users.getReferenceById(caller.id()),
                request.description().trim(), request.category(), request.amount(), vendor, date, receiptKey));
        expenses.findByProjectIdAndAmountAndExpenseDateBetweenAndIdNot(project.getId(), request.amount(),
                        date.minusDays(14), date.plusDays(14), expense.getId()).stream()
                .filter(d -> d.getStatus() != ExpenseStatus.REJECTED)
                .findFirst()
                .ifPresent(d -> expense.flag("high", "Possible duplicate of expense #" + d.getId() + " ("
                        + d.getAmount().toPlainString() + " on " + d.getExpenseDate() + ")"));
        events.publishEvent(new ExpenseSubmitted(expense.getId(), caller.companyId()));
        return ExpenseView.of(expense);
    }

    /**
     * Approves a pending expense. The project row is locked first, so the budget check and the approval
     * happen atomically even when two reviewers act at once.
     */
    @Transactional
    public ExpenseView approve(Long expenseId, AuthUser reviewer) {
        Expense expense = requireExpense(expenseId, reviewer);
        requirePending(expense);
        requireNotOwn(expense, reviewer);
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
        Expense expense = requireExpense(expenseId, reviewer);
        requirePending(expense);
        requireNotOwn(expense, reviewer);
        expense.reject(users.getReferenceById(reviewer.id()), note.trim());
        return ExpenseView.of(expense);
    }

    @Transactional(readOnly = true)
    public ReceiptLink receipt(Long expenseId, AuthUser caller) {
        Expense expense = requireExpense(expenseId, caller);
        if (expense.getReceiptKey() == null) {
            throw new NotFoundException("This expense has no receipt");
        }
        return new ReceiptLink(receipts.temporaryUrl(expense.getReceiptKey()));
    }

    private void requirePending(Expense expense) {
        if (expense.getStatus() != ExpenseStatus.PENDING) {
            throw new BusinessRuleException("Expense " + expense.getId() + " was already "
                    + expense.getStatus().name().toLowerCase());
        }
    }

    /** Separation of duties: nobody reviews their own spend. */
    private void requireNotOwn(Expense expense, AuthUser reviewer) {
        if (expense.getSubmittedBy().getId().equals(reviewer.id())) {
            throw new BusinessRuleException("You can't review an expense you submitted");
        }
    }

    private Project requireProject(Long id, AuthUser caller) {
        return projects.findByIdAndCompanyId(id, caller.companyId())
                .orElseThrow(() -> new NotFoundException("Project " + id + " not found"));
    }

    private Expense requireExpense(Long id, AuthUser caller) {
        return expenses.findByIdAndProjectCompanyId(id, caller.companyId())
                .orElseThrow(() -> new NotFoundException("Expense " + id + " not found"));
    }
}
