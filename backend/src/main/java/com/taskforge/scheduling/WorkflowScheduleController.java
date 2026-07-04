package com.taskforge.scheduling;
import com.taskforge.security.ProjectAuthorizationService; import java.util.List; import java.util.UUID;
import org.springframework.http.HttpStatus; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/projects/{projectId}/schedules")
public class WorkflowScheduleController {
 private final WorkflowScheduleService service; private final ProjectAuthorizationService authorization;
 public WorkflowScheduleController(WorkflowScheduleService service,ProjectAuthorizationService authorization){this.service=service;this.authorization=authorization;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) WorkflowSchedule create(@PathVariable UUID projectId,@RequestBody WorkflowScheduleService.CreateSchedule request,Authentication auth){authorization.requireProject(auth,projectId);return service.create(projectId,request);}
 @GetMapping List<WorkflowSchedule> list(@PathVariable UUID projectId,Authentication auth){authorization.requireProject(auth,projectId);return service.list(projectId);}
 @PostMapping("/{id}/pause") WorkflowSchedule pause(@PathVariable UUID projectId,@PathVariable UUID id,Authentication auth){authorization.requireProject(auth,projectId);return service.enabled(id,projectId,false);}
 @PostMapping("/{id}/resume") WorkflowSchedule resume(@PathVariable UUID projectId,@PathVariable UUID id,Authentication auth){authorization.requireProject(auth,projectId);return service.enabled(id,projectId,true);}
 @PostMapping("/{id}/trigger") @ResponseStatus(HttpStatus.ACCEPTED) void trigger(@PathVariable UUID projectId,@PathVariable UUID id,Authentication auth){authorization.requireProject(auth,projectId);service.triggerNow(id,projectId);}
}
