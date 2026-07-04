package com.taskforge.security;

import java.util.UUID;

public record ProjectPrincipal(UUID projectId, UUID apiKeyId) {}
