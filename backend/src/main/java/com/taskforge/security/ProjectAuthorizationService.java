package com.taskforge.security;

import com.taskforge.common.exception.NotFoundException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class ProjectAuthorizationService {
    public void requireProject(Authentication authentication, UUID projectId) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof ProjectPrincipal principal)
                || !principal.projectId().equals(projectId)) {
            throw new NotFoundException("Project not found");
        }
    }
}
