package com.taskforge.projects.api.dto;

import com.taskforge.projects.domain.Project;
import java.time.Instant;
import java.util.UUID;

public record ProjectResponse(UUID id, UUID organizationId, String name, String key, Instant createdAt, String apiKey) {
    public static ProjectResponse bootstrap(Project project, String apiKey) {
        return new ProjectResponse(project.getId(), project.getOrganizationId(), project.getName(), project.getKey(), project.getCreatedAt(), apiKey);
    }
}
