package com.sitespend.project;

import com.sitespend.auth.AuthUser;
import com.sitespend.common.NotFoundException;
import com.sitespend.company.CompanyRepository;
import com.sitespend.expense.ExpenseRepository;
import com.sitespend.expense.ExpenseStatus;
import com.sitespend.project.ProjectDtos.CreateProjectRequest;
import com.sitespend.project.ProjectDtos.ProjectSummary;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projects;
    private final ExpenseRepository expenses;
    private final CompanyRepository companies;

    public ProjectService(ProjectRepository projects, ExpenseRepository expenses, CompanyRepository companies) {
        this.projects = projects;
        this.expenses = expenses;
        this.companies = companies;
    }

    @Transactional(readOnly = true)
    public List<ProjectSummary> list(AuthUser caller) {
        return projects.findByCompanyIdOrderByCreatedAtDesc(caller.companyId()).stream()
                .map(this::summarize).toList();
    }

    @Transactional(readOnly = true)
    public ProjectSummary get(Long id, AuthUser caller) {
        return summarize(find(id, caller));
    }

    @Transactional
    public ProjectSummary create(CreateProjectRequest request, AuthUser caller) {
        String location = request.location() == null || request.location().isBlank() ? null : request.location().trim();
        Project saved = projects.save(new Project(companies.getReferenceById(caller.companyId()),
                request.name().trim(), request.client().trim(), location, request.budget()));
        return summarize(saved);
    }

    /** Loads a project only if it belongs to the caller's company; otherwise it does not exist for them. */
    public Project find(Long id, AuthUser caller) {
        return projects.findByIdAndCompanyId(id, caller.companyId())
                .orElseThrow(() -> new NotFoundException("Project " + id + " not found"));
    }

    public ProjectSummary summarize(Project project) {
        BigDecimal approved = expenses.sumAmount(project.getId(), ExpenseStatus.APPROVED);
        BigDecimal pending = expenses.sumAmount(project.getId(), ExpenseStatus.PENDING);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        BigDecimal recent = expenses.sumApprovedSince(project.getId(), today.minusDays(Forecast.WINDOW_DAYS));
        Forecast forecast = Forecast.of(project.getBudget(), approved, pending, recent, today);
        return new ProjectSummary(project.getId(), project.getName(), project.getClient(), project.getLocation(),
                project.getBudget(), approved, pending, project.getBudget().subtract(approved), forecast);
    }
}
