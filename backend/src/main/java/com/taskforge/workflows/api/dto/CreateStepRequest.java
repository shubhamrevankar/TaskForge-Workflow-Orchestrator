package com.taskforge.workflows.api.dto;

import tools.jackson.databind.JsonNode;
import com.taskforge.workflows.domain.enums.StepType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateStepRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = "^[a-z][a-z0-9_]*$") String key,
        @NotBlank @Size(max = 200) String name,
        @NotNull StepType type,
        @Size(max = 120) String nextStep,
        @NotNull JsonNode config,
        @NotNull @Valid RetryPolicyRequest retryPolicy,
        @Min(1) @Max(86400) int timeoutSeconds) {}
