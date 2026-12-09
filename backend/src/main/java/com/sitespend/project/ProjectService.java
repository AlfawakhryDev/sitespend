package com.sitespend.project;

import com.sitespend.common.NotFoundException;
import com.sitespend.expense.ExpenseRepository;
import com.sitespend.expense.ExpenseStatus;
import com.sitespend.project.ProjectDtos.CreateProjectRequest;
import com.sitespend.project.ProjectDtos.ProjectSummary;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projects;
    private final ExpenseRepository expenses;

    public ProjectService(ProjectRepository projects, ExpenseRepository expenses) {
        this.projects = projects;
        this.expenses = expenses;
    }

    @Transactional(readOnly = true)
    public List<ProjectSummary> list() {
        return projects.findAll(Sort.by("createdAt").descending()).stream().map(this::summarize).toList();
    }

    @Transactional(readOnly = true)
    public ProjectSummary get(Long id) {
        return summarize(find(id));
    }

    @Transactional
    public ProjectSummary create(CreateProjectRequest request) {
        Project saved = projects.save(new Project(request.name().trim(), request.client().trim(), request.budget()));
        return summarize(saved);
    }

    public Project find(Long id) {
        return projects.findById(id).orElseThrow(() -> new NotFoundException("Project " + id + " not found"));
    }

    private ProjectSummary summarize(Project project) {
        BigDecimal approved = expenses.sumAmount(project.getId(), ExpenseStatus.APPROVED);
        BigDecimal pending = expenses.sumAmount(project.getId(), ExpenseStatus.PENDING);
        return new ProjectSummary(project.getId(), project.getName(), project.getClient(), project.getBudget(),
                approved, pending, project.getBudget().subtract(approved));
    }
}
