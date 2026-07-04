package com.taskforge.scheduling;
import java.time.Instant; import java.util.List; import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository; import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface WorkflowScheduleRepository extends JpaRepository<WorkflowSchedule, UUID> {
    List<WorkflowSchedule> findAllByProjectIdOrderByNextFireAt(UUID projectId);
    @Query(value="SELECT * FROM workflow_schedules WHERE enabled AND next_fire_at <= :now ORDER BY next_fire_at FOR UPDATE SKIP LOCKED LIMIT :limit", nativeQuery=true)
    List<WorkflowSchedule> lockDue(@Param("now") Instant now, @Param("limit") int limit);
}
