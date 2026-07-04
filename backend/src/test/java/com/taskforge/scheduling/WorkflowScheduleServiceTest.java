package com.taskforge.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import com.taskforge.common.exception.ValidationException;
import com.taskforge.workflows.repository.WorkflowDefinitionRepository;
import com.taskforge.workflows.service.WorkflowExecutionService;
import java.time.Clock; import java.time.Instant; import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class WorkflowScheduleServiceTest {
    private final WorkflowScheduleService service = new WorkflowScheduleService(
            mock(WorkflowScheduleRepository.class), mock(WorkflowDefinitionRepository.class),
            mock(WorkflowExecutionService.class), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    @Test void calculatesOccurrenceInConfiguredTimezoneAcrossDst() {
        Instant next=service.next("0 30 9 * * *","America/New_York",Instant.parse("2026-03-08T12:00:00Z"));
        assertThat(next).isEqualTo(Instant.parse("2026-03-08T13:30:00Z"));
    }
    @Test void rejectsBadCronOrTimezone() {
        assertThatThrownBy(()->service.next("bad","UTC",Instant.EPOCH)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(()->service.next("0 0 0 * * *","Mars/Base",Instant.EPOCH)).isInstanceOf(ValidationException.class);
    }
}
