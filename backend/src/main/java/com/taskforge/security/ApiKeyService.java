package com.taskforge.security;

import com.taskforge.common.exception.NotFoundException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApiKeyService {
    private final ApiKeyRepository repository;
    private final ApiKeyHasher hasher;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public ApiKeyService(ApiKeyRepository repository, ApiKeyHasher hasher, Clock clock) {
        this.repository = repository;
        this.hasher = hasher;
        this.clock = clock;
    }

    @Transactional
    public IssuedApiKey issue(UUID projectId, String name, Instant expiresAt) {
        byte[] random = new byte[32];
        secureRandom.nextBytes(random);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        String prefix = secret.substring(0, 10);
        String plaintext = "tfk_" + prefix + "_" + secret;
        ApiKey key = ApiKey.create(projectId, name, "tfk_" + prefix, hasher.hash(plaintext), Instant.now(clock), expiresAt);
        repository.save(key);
        return new IssuedApiKey(key, plaintext);
    }

    @Transactional
    public ApiKey authenticate(String plaintext) {
        Instant now = Instant.now(clock);
        ApiKey key = repository.findByKeyHash(hasher.hash(plaintext))
                .filter(candidate -> candidate.isActive(now))
                .orElseThrow(() -> new NotFoundException("API key not found"));
        key.markUsed(now);
        return key;
    }

    @Transactional(readOnly = true)
    public List<ApiKey> list(UUID projectId) {
        return repository.findAllByProjectIdOrderByCreatedAtDesc(projectId);
    }

    @Transactional
    public void revoke(UUID projectId, UUID keyId) {
        ApiKey key = repository.findById(keyId)
                .filter(candidate -> candidate.getProjectId().equals(projectId))
                .orElseThrow(() -> new NotFoundException("API key not found"));
        if (key.getRevokedAt() == null) {
            key.revoke(Instant.now(clock));
        }
    }

    public record IssuedApiKey(ApiKey key, String plaintext) {}
}
