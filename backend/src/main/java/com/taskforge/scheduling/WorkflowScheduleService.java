package com.taskforge.scheduling;

import com.taskforge.common.exception.NotFoundException;
import com.taskforge.common.exception.ValidationException;
import com.taskforge.workflows.repository.WorkflowDefinitionRepository;
import com.taskforge.workflows.service.WorkflowExecutionService;
import java.time.Clock; import java.time.Instant; import java.time.ZoneId; import java.time.ZonedDateTime;
import java.util.List; import java.util.UUID;
import org.springframework.scheduling.support.CronExpression; import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional; import tools.jackson.databind.JsonNode;

@Service
public class WorkflowScheduleService {
    private final WorkflowScheduleRepository repository; private final WorkflowDefinitionRepository definitions;
    private final WorkflowExecutionService execution; private final Clock clock;
    public WorkflowScheduleService(WorkflowScheduleRepository repository, WorkflowDefinitionRepository definitions,
            WorkflowExecutionService execution, Clock clock) { this.repository=repository; this.definitions=definitions; this.execution=execution; this.clock=clock; }
    @Transactional public WorkflowSchedule create(UUID projectId, CreateSchedule request) {
        var definition=definitions.findByProjectIdAndKey(projectId, request.workflowKey()).orElseThrow(()->new NotFoundException("Workflow not found"));
        Instant now=Instant.now(clock); Instant next=next(request.cronExpression(), request.timezone(), now);
        String policy=request.misfirePolicy()==null?"SKIP":request.misfirePolicy();
        if(!List.of("SKIP","FIRE_ONCE").contains(policy)) throw new ValidationException("Unsupported misfire policy");
        return repository.save(WorkflowSchedule.create(projectId, definition.getId(), request.workflowKey(), request.cronExpression(), request.timezone(), request.input(), policy, next, now));
    }
    @Transactional(readOnly=true) public List<WorkflowSchedule> list(UUID projectId){return repository.findAllByProjectIdOrderByNextFireAt(projectId);}
    @Transactional public WorkflowSchedule enabled(UUID id, UUID projectId, boolean enabled){var s=require(id,projectId);s.setEnabled(enabled,Instant.now(clock));return s;}
    @Transactional public void triggerNow(UUID id, UUID projectId){var s=require(id,projectId); execution.trigger(projectId,s.getWorkflowKey(),"schedule-manual:"+id+":"+UUID.randomUUID(),s.getInputJson());}
    @Transactional public int fireDue(int limit) {
        Instant now=Instant.now(clock); var due=repository.lockDue(now,limit);
        due.forEach(s->{Instant occurrence=s.getNextFireAt(); s.fired(occurrence,next(s.getCronExpression(),s.getTimezone(),now));
            execution.trigger(s.getProjectId(),s.getWorkflowKey(),"schedule:"+s.getId()+":"+occurrence,s.getInputJson());});
        return due.size();
    }
    private WorkflowSchedule require(UUID id,UUID projectId){var s=repository.findById(id).orElseThrow(()->new NotFoundException("Schedule not found"));if(!s.getProjectId().equals(projectId))throw new NotFoundException("Schedule not found");return s;}
    Instant next(String expression,String timezone,Instant after){try{ZoneId zone=ZoneId.of(timezone);ZonedDateTime value=CronExpression.parse(expression).next(after.atZone(zone));if(value==null)throw new ValidationException("Cron has no next occurrence");return value.toInstant();}catch(RuntimeException ex){throw new ValidationException("Invalid cron expression or timezone");}}
    public record CreateSchedule(String workflowKey,String cronExpression,String timezone,JsonNode input,String misfirePolicy){}
}
