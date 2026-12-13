package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.user.TempSignUser;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * wfapi1 M3 批次：TaskSignService 门面读侧收敛行为锁定。
 *
 * <p>锁三件事：① stepId 分支判定逐字保持（null/空串走 listByInstId，
 * 非空走 listByInstIdAndStepId）；② 端口结果原样透传不加工；
 * ③ 待办读走 listPendingByUserId 单参原样转交。
 */
@Tag("dev")
@DisplayName("临时会签门面读侧收敛行为锁定（wfapi1）")
class TaskSignServiceTempSignReadLockTest {

    private final FlowableEngineGateway engine = mock(FlowableEngineGateway.class);
    private final OpinionRepository opinionRepository = mock(OpinionRepository.class);
    private final StepSignUserRepository stepSignUserRepository = mock(StepSignUserRepository.class);
    private final SysUserRepository sysUserRepository = mock(SysUserRepository.class);
    private final TempSignUserRepository tempSignUserRepository = mock(TempSignUserRepository.class);
    private final TaskSupportService taskSupportService = mock(TaskSupportService.class);
    private final StepInstanceRepository stepInstanceRepository = mock(StepInstanceRepository.class);

    private final TaskSignService service = new TaskSignService(engine, opinionRepository,
            stepSignUserRepository, sysUserRepository, tempSignUserRepository,
            taskSupportService, stepInstanceRepository);

    @Test
    @DisplayName("getTempSignUsers：stepId 非空走 listByInstIdAndStepId，结果原样透传")
    void stepId非空走步骤分支() {
        List<TempSignUser> rows = List.of(new TempSignUser());
        when(tempSignUserRepository.listByInstIdAndStepId("inst-1", "step-1")).thenReturn(rows);
        assertSame(rows, service.getTempSignUsers("inst-1", "step-1"));
        verify(tempSignUserRepository).listByInstIdAndStepId("inst-1", "step-1");
    }

    @Test
    @DisplayName("getTempSignUsers：stepId 为 null 走 listByInstId，结果原样透传")
    void stepId为null走实例分支() {
        List<TempSignUser> rows = List.of(new TempSignUser());
        when(tempSignUserRepository.listByInstId("inst-1")).thenReturn(rows);
        assertSame(rows, service.getTempSignUsers("inst-1", null));
        verify(tempSignUserRepository).listByInstId("inst-1");
    }

    @Test
    @DisplayName("getTempSignUsers：stepId 为空串走 listByInstId（isEmpty 判定逐字保持）")
    void stepId为空串走实例分支() {
        List<TempSignUser> rows = List.of();
        when(tempSignUserRepository.listByInstId("inst-1")).thenReturn(rows);
        assertSame(rows, service.getTempSignUsers("inst-1", ""));
        verify(tempSignUserRepository).listByInstId("inst-1");
    }

    @Test
    @DisplayName("getPendingTempSignTasks：单参原样转交 listPendingByUserId，结果原样透传")
    void 待办读单参转交() {
        List<TempSignUser> rows = List.of(new TempSignUser());
        when(tempSignUserRepository.listPendingByUserId("u1")).thenReturn(rows);
        assertSame(rows, service.getPendingTempSignTasks("u1"));
        verify(tempSignUserRepository).listPendingByUserId("u1");
        verifyNoInteractions(stepSignUserRepository, sysUserRepository, opinionRepository);
    }
}