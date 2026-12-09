package com.sitespend.expense;

import com.sitespend.auth.AuthUser;
import com.sitespend.expense.ExpenseDtos.ExpenseView;
import com.sitespend.expense.ExpenseDtos.ReceiptLink;
import com.sitespend.expense.ExpenseDtos.RejectRequest;
import com.sitespend.expense.ExpenseDtos.SubmitExpenseRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ExpenseController {

    private final ExpenseService service;

    public ExpenseController(ExpenseService service) {
        this.service = service;
    }

    @GetMapping("/expenses")
    public List<ExpenseView> list(@RequestParam(required = false) ExpenseStatus status,
                                  @AuthenticationPrincipal AuthUser caller) {
        return service.recent(caller, status);
    }

    @GetMapping("/projects/{projectId}/expenses")
    public List<ExpenseView> forProject(@PathVariable Long projectId, @AuthenticationPrincipal AuthUser caller) {
        return service.forProject(projectId, caller);
    }

    @PostMapping("/projects/{projectId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SITE_MANAGER','OWNER')")
    public ExpenseView submit(@PathVariable Long projectId, @Valid @RequestBody SubmitExpenseRequest request,
                              @AuthenticationPrincipal AuthUser caller) {
        return service.submit(projectId, request, caller);
    }

    @GetMapping("/expenses/pending")
    @PreAuthorize("hasAnyRole('FINANCE','OWNER')")
    public List<ExpenseView> pending(@AuthenticationPrincipal AuthUser caller) {
        return service.pending(caller);
    }

    @PostMapping("/expenses/{id}/approve")
    @PreAuthorize("hasAnyRole('FINANCE','OWNER')")
    public ExpenseView approve(@PathVariable Long id, @AuthenticationPrincipal AuthUser caller) {
        return service.approve(id, caller);
    }

    @PostMapping("/expenses/{id}/reject")
    @PreAuthorize("hasAnyRole('FINANCE','OWNER')")
    public ExpenseView reject(@PathVariable Long id, @Valid @RequestBody RejectRequest request,
                              @AuthenticationPrincipal AuthUser caller) {
        return service.reject(id, request.note(), caller);
    }

    @GetMapping("/expenses/{id}/receipt")
    public ReceiptLink receipt(@PathVariable Long id, @AuthenticationPrincipal AuthUser caller) {
        return service.receipt(id, caller);
    }
}
