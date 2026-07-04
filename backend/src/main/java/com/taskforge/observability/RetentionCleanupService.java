package com.taskforge.observability;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "taskforge.retention.cleanup-enabled", havingValue = "true")
public class RetentionCleanupService {
    private final JdbcTemplate jdbcTemplate;
    private final int publishedOutboxDays;

    public RetentionCleanupService(JdbcTemplate jdbcTemplate,
            @Value("${taskforge.retention.published-outbox-days:7}") int publishedOutboxDays) {
        this.jdbcTemplate = jdbcTemplate;
        this.publishedOutboxDays = Math.max(publishedOutboxDays, 1);
    }

    @Scheduled(cron = "${taskforge.retention.cleanup-cron:0 15 3 * * *}")
    @Transactional
    public int cleanPublishedOutbox() {
        return jdbcTemplate.update("DELETE FROM outbox_messages WHERE status='PUBLISHED' "
                + "AND published_at < now() - make_interval(days => ?)", publishedOutboxDays);
    }
}
