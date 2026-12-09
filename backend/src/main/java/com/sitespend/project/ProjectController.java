package com.sitespend.project;

import com.sitespend.auth.AuthUser;
import com.sitespend.project.ProjectDtos.CreateProjectRequest;
import com.sitespend.project.ProjectDtos.ProjectSummary;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService service;

    public ProjectController(ProjectService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProjectSummary> list(@AuthenticationPrincipal AuthUser caller) {
        return service.list(caller);
    }

    @GetMapping("/{id}")
    public ProjectSummary get(@PathVariable Long id, @AuthenticationPrincipal AuthUser caller) {
        return service.get(id, caller);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','FINANCE')")
    public ProjectSummary create(@Valid @RequestBody CreateProjectRequest request,
                                 @AuthenticationPrincipal AuthUser caller) {
        return service.create(request, caller);
    }
}
