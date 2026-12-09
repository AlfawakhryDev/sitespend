package com.sitespend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sitespend.auth.AuthUser;
import com.sitespend.common.BusinessRuleException;
import com.sitespend.company.Company;
import com.sitespend.expense.Expense;
import com.sitespend.expense.ExpenseCategory;
import com.sitespend.expense.ExpenseRepository;
import com.sitespend.expense.ExpenseService;
import com.sitespend.expense.ExpenseStatus;
import com.sitespend.project.Project;
import com.sitespend.project.ProjectRepository;
import com.sitespend.receipt.InMemoryReceiptStore;
import com.sitespend.user.Role;
import com.sitespend.user.User;
import com.sitespend.user.UserRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

/** Unit tests for the approval rules, with the repositories mocked out. */
class ExpenseServiceTest {

    private final ExpenseRepository expenses = mock(ExpenseRepository.class);
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ExpenseService service = new ExpenseService(expenses, projects, users, new InMemoryReceiptStore(),
            mock(ApplicationEventPublisher.class));

    private final Company company = new Company("Acme", false);
    private final AuthUser reviewer = new AuthUser(2L, 7L, "finance@x.dev", "Sara Nabil", Role.FINANCE);
    private User manager;
    private Project project;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(company, "id", 7L);
        manager = new User(company, "m@x.dev", "hash", "Omar Hassan", Role.SITE_MANAGER);
        ReflectionTestUtils.setField(manager, "id", 1L);
        project = new Project(company, "Tower", "Client", null, new BigDecimal("1000.00"));
        ReflectionTestUtils.setField(project, "id", 1L);
        when(projects.findByIdForUpdate(1L)).thenReturn(Optional.of(project));
        when(users.getReferenceById(any())).thenReturn(new User(company, "f@x.dev", "hash", "Sara Nabil", Role.FINANCE));
    }

    private Expense pendingExpense(String amount) {
        Expense expense = new Expense(project, manager, "Cement", ExpenseCategory.MATERIALS, new BigDecimal(amount));
        ReflectionTestUtils.setField(expense, "id", 10L);
        when(expenses.findByIdAndProjectCompanyId(10L, 7L)).thenReturn(Optional.of(expense));
        return expense;
    }

    @Test
    void approvesWhenWithinBudget() {
        Expense expense = pendingExpense("200.00");
        when(expenses.sumAmount(1L, ExpenseStatus.APPROVED)).thenReturn(new BigDecimal("800.00"));

        service.approve(10L, reviewer);

        assertEquals(ExpenseStatus.APPROVED, expense.getStatus());
    }

    @Test
    void refusesWhenApprovalWouldExceedBudget() {
        Expense expense = pendingExpense("200.01");
        when(expenses.sumAmount(1L, ExpenseStatus.APPROVED)).thenReturn(new BigDecimal("800.00"));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.approve(10L, reviewer));

        assertEquals("Approving this expense would exceed the project budget by 0.01", ex.getMessage());
        assertEquals(ExpenseStatus.PENDING, expense.getStatus());
    }

    @Test
    void refusesToReviewTwice() {
        Expense expense = pendingExpense("50.00");
        expense.reject(manager, "Duplicate");

        assertThrows(BusinessRuleException.class, () -> service.approve(10L, reviewer));
    }

    @Test
    void refusesSelfApproval() {
        pendingExpense("50.00");
        AuthUser self = new AuthUser(1L, 7L, "m@x.dev", "Omar Hassan", Role.OWNER);

        assertThrows(BusinessRuleException.class, () -> service.approve(10L, self));
    }
}
