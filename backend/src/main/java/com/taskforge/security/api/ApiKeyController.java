package com.taskforge.security.api;

import com.taskforge.security.ApiKey;
import com.taskforge.security.ApiKeyService;
import com.taskforge.security.ProjectAuthorizationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/api-keys")
public class ApiKeyController {
    private final ApiKeyService service;
    private final ProjectAuthorizationService authorization;

    public ApiKeyController(ApiKeyService service, ProjectAuthorizationService authorization) {
        this.service = service;
        this.authorization = authorization;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IssuedKeyResponse issue(@PathVariable UUID projectId, Authentication authentication,
            @Valid @RequestBody IssueKeyRequest request) {
        authorization.requireProject(authentication, projectId);
        ApiKeyService.IssuedApiKey issued = service.issue(projectId, request.name(), request.expiresAt());
        return IssuedKeyResponse.from(issued);
    }

    @GetMapping
    public List<KeyResponse> list(@PathVariable UUID projectId, Authentication authentication) {
        authorization.requireProject(authentication, projectId);
        return service.list(projectId).stream().map(KeyResponse::from).toList();
    }

    @DeleteMapping("/{keyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable UUID projectId, @PathVariable UUID keyId, Authentication authentication) {
        authorization.requireProject(authentication, projectId);
        service.revoke(projectId, keyId);
    }

    public record IssueKeyRequest(@NotBlank @Size(max = 120) String name, Instant expiresAt) {}
    public record IssuedKeyResponse(UUID id, String name, String prefix, String apiKey, Instant expiresAt) {
        static IssuedKeyResponse from(ApiKeyService.IssuedApiKey issued) {
            ApiKey key = issued.key();
            return new IssuedKeyResponse(key.getId(), key.getName(), key.getKeyPrefix(), issued.plaintext(), key.getExpiresAt());
        }
    }
    public record KeyResponse(UUID id, String name, String prefix, Instant createdAt, Instant expiresAt, Instant revokedAt) {
        static KeyResponse from(ApiKey key) {
            return new KeyResponse(key.getId(), key.getName(), key.getKeyPrefix(), key.getCreatedAt(), key.getExpiresAt(), key.getRevokedAt());
        }
    }
}
