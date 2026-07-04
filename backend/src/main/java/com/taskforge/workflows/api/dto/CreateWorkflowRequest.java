package com.taskforge.workflows.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateWorkflowRequest(
        @NotBlank @Size(max = 120) @Pattern(regexp = "^[a-z][a-z0-9_]*$") String key,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 2000) String description,
        @NotBlank @Size(max = 120) String startStep,
        @NotEmpty @Size(max = 200) List<@Valid CreateStepRequest> steps) {}
