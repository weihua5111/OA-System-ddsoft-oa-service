package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessOperateLogRepositoryAdapter} 第二批新增方法的委托契约测试
 * （AD-002 第二批，TaskExecutionService 注入端口化）。
 *
 * <p>钉死：insertSafe 走 insertSafe 自定义 SQL（不是 BaseMapper.insert，列集不同不可互换）、
 * 领域模型 → PO 逐字段互转不丢字段、不吞异常。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcessOperateLogRepositoryAdapter insertSafe 委托契约")
@Tag("dev")
class ProcessOperateLogRepositoryAdapterTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";
    private static final String TASK_ID = "task-001";

    @Mock
    private ProcessOperateLogMapper processOperateLogMapper;

    @InjectMocks
    private ProcessOperateLogRepositoryAdapter adapter;

    @Test
    @DisplayName("insertSafe：走 insertSafe 自定义 SQL（非 BaseMapper.insert），逐字段转 PO 不丢字段")
    void insertSafe_should_use_insert_safe_sql_and_map_all_fields() {
        ProcessOperateLog log = new ProcessOperateLog();
        log.setId(9L);
        log.setLogId("log-001");
        log.setProcessInstanceId(INST_ID);
        log.setStepInstanceId(STEP_ID);
        log.setTaskId(TASK_ID);
        log.setOperator("1001");
        log.setAction("REJECT");
        log.setOperateType("REJECT");
        log.setComment("驳回：材料不全");
        log.setApprovalResult("2");
        log.setOperateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        log.setDelFlag(0);
        when(processOperateLogMapper.insertSafe(any(ProcessOperateLogPO.class))).thenReturn(1);

        int affected = adapter.insertSafe(log);

        assertThat(affected).isEqualTo(1);
        ArgumentCaptor<ProcessOperateLogPO> captor = ArgumentCaptor.forClass(ProcessOperateLogPO.class);
        verify(processOperateLogMapper).insertSafe(captor.capture());
        ProcessOperateLogPO po = captor.getValue();
        assertThat(po.getId()).isEqualTo(9L);
        assertThat(po.getLogId()).isEqualTo("log-001");
        assertThat(po.getProcessInstanceId()).isEqualTo(INST_ID);
        assertThat(po.getStepInstanceId()).isEqualTo(STEP_ID);
        assertThat(po.getTaskId()).isEqualTo(TASK_ID);
        assertThat(po.getOperator()).isEqualTo("1001");
        assertThat(po.getAction()).isEqualTo("REJECT");
        assertThat(po.getOperateType()).isEqualTo("REJECT");
        assertThat(po.getComment()).isEqualTo("驳回：材料不全");
        assertThat(po.getApprovalResult()).isEqualTo("2");
        assertThat(po.getOperateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getDelFlag()).isEqualTo(0);
        verifyNoMoreInteractions(processOperateLogMapper);
    }

    @Test
    @DisplayName("insertSafe：Mapper 异常原样上抛，不吞不降级")
    void insertSafe_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        when(processOperateLogMapper.insertSafe(any(ProcessOperateLogPO.class))).thenThrow(boom);

        assertThatThrownBy(() -> adapter.insertSafe(new ProcessOperateLog()))
                .isSameAs(boom);
    }
}