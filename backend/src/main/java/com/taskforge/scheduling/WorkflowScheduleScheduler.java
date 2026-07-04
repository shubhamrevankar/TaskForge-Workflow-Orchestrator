package com.taskforge.scheduling;
import org.springframework.beans.factory.annotation.Value; import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled; import org.springframework.stereotype.Component;
@Component @ConditionalOnProperty(name="taskforge.schedules.scheduler-enabled",havingValue="true")
public class WorkflowScheduleScheduler { private final WorkflowScheduleService service; private final int batch;
 public WorkflowScheduleScheduler(WorkflowScheduleService service,@Value("${taskforge.schedules.batch-size:50}")int batch){this.service=service;this.batch=batch;}
 @Scheduled(fixedDelayString="${taskforge.schedules.poll-delay-ms:1000}") void tick(){service.fireDue(batch);}
}
