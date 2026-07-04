package com.taskforge.workflows.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateEdgeRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = "^[a-z][a-z0-9_]*$") String source,
        @NotBlank @Size(max = 120) @Pattern(regexp = "^[a-z][a-z0-9_]*$") String target) {}
