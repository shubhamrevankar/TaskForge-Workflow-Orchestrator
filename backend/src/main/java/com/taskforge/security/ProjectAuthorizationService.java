package com.taskforge.security;

import com.taskforge.common.exception.NotFoundException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;

@Service
public class ProjectAuthorizationService {
    public void requireProject(Authentication authentication, UUID projectId) {
        boolean apiKey = authentication != null && authentication.getPrincipal() instanceof ProjectPrincipal principal
                && principal.projectId().equals(projectId);
        boolean oidc = authentication instanceof JwtAuthenticationToken jwt
                && jwt.getToken().getClaimAsStringList("project_ids") != null
                && jwt.getToken().getClaimAsStringList("project_ids").contains(projectId.toString());
        if (!apiKey && !oidc) {
            throw new NotFoundException("Project not found");
        }
    }

    public void requirePermission(Authentication authentication, UUID projectId, Permission permission) {
        requireProject(authentication, projectId);
        if (authentication.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals(permission.authority()))) {
            throw new AccessDeniedException("Missing permission " + permission.name());
        }
    }
}
