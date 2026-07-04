package com.taskforge.projects.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateProjectRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(min = 2, max = 80) @Pattern(regexp = "^[a-z][a-z0-9_-]+$") String key) {}
