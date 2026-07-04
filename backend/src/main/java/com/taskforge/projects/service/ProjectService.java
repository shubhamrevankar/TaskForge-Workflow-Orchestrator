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

@Service
public class ProjectService {
    private final ProjectRepository repository;
    private final ApiKeyService apiKeyService;
    private final Clock clock;

    public ProjectService(ProjectRepository repository, ApiKeyService apiKeyService, Clock clock) {
        this.repository = repository;
        this.apiKeyService = apiKeyService;
        this.clock = clock;
    }

    @Transactional
    public ProjectResponse create(CreateProjectRequest request) {
        try {
            Project project = repository.saveAndFlush(
                    Project.create(request.name().trim(), request.key(), Instant.now(clock)));
            ApiKeyService.IssuedApiKey key = apiKeyService.issue(project.getId(), "Bootstrap key", null);
            return ProjectResponse.bootstrap(project, key.plaintext());
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("Project key already exists");
        }
    }
}
