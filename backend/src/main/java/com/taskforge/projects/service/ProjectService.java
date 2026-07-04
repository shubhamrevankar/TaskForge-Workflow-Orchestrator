package com.taskforge.projects.service;

import com.taskforge.common.exception.ConflictException;
import com.taskforge.projects.api.dto.CreateProjectRequest;
import com.taskforge.projects.api.dto.ProjectResponse;
import com.taskforge.projects.domain.Project;
import com.taskforge.projects.repository.ProjectRepository;
import com.taskforge.security.ApiKeyService;
import java.time.Clock;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.taskforge.tenancy.Organization;
import com.taskforge.tenancy.OrganizationRepository;

@Service
public class ProjectService {
    private final ProjectRepository repository;
    private final ApiKeyService apiKeyService;
    private final Clock clock;
    private final OrganizationRepository organizations;

    public ProjectService(ProjectRepository repository, ApiKeyService apiKeyService, Clock clock,
            OrganizationRepository organizations) {
        this.repository = repository;
        this.apiKeyService = apiKeyService;
        this.clock = clock;
        this.organizations = organizations;
    }

    @Transactional
    public ProjectResponse create(CreateProjectRequest request) {
        try {
            Instant now = Instant.now(clock);
            Organization organization = organizations.save(Organization.create(request.name().trim(), now));
            Project project = repository.saveAndFlush(
                    Project.create(organization.getId(), request.name().trim(), request.key(), now));
            ApiKeyService.IssuedApiKey key = apiKeyService.issue(project.getId(), "Bootstrap key", null);
            return ProjectResponse.bootstrap(project, key.plaintext());
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("Project key already exists");
        }
    }
}
