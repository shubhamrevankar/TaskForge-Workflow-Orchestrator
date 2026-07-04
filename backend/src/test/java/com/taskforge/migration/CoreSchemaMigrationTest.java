package com.taskforge.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.taskforge.TestcontainersConfiguration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CoreSchemaMigrationTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void createsCoreTablesAndIndexes() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT tablename FROM pg_tables WHERE schemaname = 'public'", String.class);
        assertThat(tables).contains(
                "projects",
                "workflow_definitions",
                "workflow_versions",
                "workflow_step_definitions",
                "workflow_runs",
                "step_runs",
                "workflow_events");

        List<String> indexes = jdbcTemplate.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'public'", String.class);
        assertThat(indexes).contains(
                "idx_step_runs_status_available",
                "idx_step_runs_retry",
                "idx_step_runs_lease",
                "idx_step_runs_workflow",
                "idx_workflow_events_run_time");
    }

    @Test
    void enforcesCoreUniquenessAndStatusConstraints() {
        UUID firstProject = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO projects(id, name, key) VALUES (?, ?, ?)",
                firstProject,
                "First project",
                "migration_test");

        assertThatThrownBy(() -> jdbcTemplate.update(
                        "INSERT INTO projects(id, name, key) VALUES (?, ?, ?)",
                        UUID.randomUUID(),
                        "Duplicate project",
                        "migration_test"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                        "INSERT INTO projects(id, name, key) VALUES (?, ?, ?)",
                        UUID.randomUUID(),
                        "Invalid key",
                        "INVALID KEY"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
