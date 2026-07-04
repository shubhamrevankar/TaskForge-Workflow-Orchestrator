package com.taskforge.observability;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class OperationalMetrics implements MeterBinder {
    private final JdbcTemplate jdbcTemplate;

    public OperationalMetrics(JdbcTemplate jdbcTemplate) { this.jdbcTemplate = jdbcTemplate; }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("taskforge.workflow.runs.active", this, metrics -> metrics.count(
                        "SELECT count(*) FROM workflow_runs WHERE status IN ('RUNNING','WAITING')"))
                .description("Active and waiting workflow runs").register(registry);
        Gauge.builder("taskforge.worker.active", this, metrics -> metrics.count(
                        "SELECT count(*) FROM workers WHERE status = 'ACTIVE'"))
                .description("Registered active workers").register(registry);
        Gauge.builder("taskforge.worker.stale", this, metrics -> metrics.count(
                        "SELECT count(*) FROM workers WHERE status='ACTIVE' AND last_heartbeat_at < now()-interval '30 seconds'"))
                .description("Workers with stale heartbeats").register(registry);
        Gauge.builder("taskforge.outbox.pending", this, metrics -> metrics.count(
                        "SELECT count(*) FROM outbox_messages WHERE status <> 'PUBLISHED'"))
                .description("Unpublished outbox messages").register(registry);
        Gauge.builder("taskforge.deadletter.active", this, metrics -> metrics.count(
                        "SELECT count(*) FROM dead_letter_steps WHERE replayed = false"))
                .description("Unreplayed dead-letter steps").register(registry);
    }

    private double count(String sql) {
        try { Long result = jdbcTemplate.queryForObject(sql, Long.class); return result == null ? 0 : result; }
        catch (DataAccessException exception) { return Double.NaN; }
    }
}
