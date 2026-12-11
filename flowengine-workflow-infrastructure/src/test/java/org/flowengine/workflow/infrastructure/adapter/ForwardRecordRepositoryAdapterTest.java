package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.ForwardRecord;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO;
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
 * {@link ForwardRecordRepositoryAdapter} 第二批新增方法的委托契约测试
 * （AD-002 第二批，TaskForwardService 注入端口化）。
 *
 * <p>钉死三件事：insert 走 BaseMapper.insert（不是 insertForwardRecord，列集不同不可互换）、
 * 领域模型 → PO 逐字段互转不丢字段、布尔判定方法参数原样透传 / 不吞异常。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ForwardRecordRepositoryAdapter 第二批委托契约")
@Tag("dev")
class ForwardRecordRepositoryAdapterTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";
    private static final String TASK_ID = "task-001";

    @Mock
    private ForwardRecordMapper forwardRecordMapper;

    @InjectMocks
    private ForwardRecordRepositoryAdapter adapter;

    private static ForwardRecord fullRecord() {
        ForwardRecord record = new ForwardRecord();
        record.setId(9L);
        record.setForwardRecordId("fr-001");
        record.setInstId(INST_ID);
        record.setProcKey("leaveProcess");
        record.setStepId(STEP_ID);
        record.setStepName("部门审批");
        record.setTaskId(TASK_ID);
        record.setFromUserId("1001");
        record.setFromUserName("张三");
        record.setFromDeptName("研发部");
        record.setToUserId("1002");
        record.setToUserName("李四");
        record.setToDeptName("人事部");
        record.setForwardUserId("1003");
        record.setForwardUserName("王五");
        record.setForwardTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        record.setForwardOpinion("请协助办理");
        record.setForwardStatus(0);
        record.setHandleTime(LocalDateTime.of(2026, 12, 12, 11, 0));
        record.setHandleResult("ok");
        record.setKeepOriginalPermission(1);
        record.setOriginalCanHandle(1);
        record.setNewTaskId("task-002");
        record.setForwardLevel(1);
        record.setParentForwardId("fr-000");
        record.setVariablesSnapshot("{}");
        record.setNotifyStatus(2);
        record.setRemark("备注");
        record.setDelFlag(0);
        record.setCreateTime(LocalDateTime.of(2026, 12, 12, 9, 0));
        record.setUpdateTime(LocalDateTime.of(2026, 12, 12, 9, 30));
        return record;
    }

    @Test
    @DisplayName("insert：走 BaseMapper.insert（非 insertForwardRecord），逐字段转 PO 不丢字段")
    void insert_should_use_base_mapper_insert_and_map_all_fields() {
        when(forwardRecordMapper.insert(any(ForwardRecordPO.class))).thenReturn(1);

        int affected = adapter.insert(fullRecord());

        assertThat(affected).isEqualTo(1);
        ArgumentCaptor<ForwardRecordPO> captor = ArgumentCaptor.forClass(ForwardRecordPO.class);
        verify(forwardRecordMapper).insert(captor.capture());
        ForwardRecordPO po = captor.getValue();
        assertThat(po.getId()).isEqualTo(9L);
        assertThat(po.getForwardRecordId()).isEqualTo("fr-001");
        assertThat(po.getInstId()).isEqualTo(INST_ID);
        assertThat(po.getProcKey()).isEqualTo("leaveProcess");
        assertThat(po.getStepId()).isEqualTo(STEP_ID);
        assertThat(po.getStepName()).isEqualTo("部门审批");
        assertThat(po.getTaskId()).isEqualTo(TASK_ID);
        assertThat(po.getFromUserId()).isEqualTo("1001");
        assertThat(po.getFromUserName()).isEqualTo("张三");
        assertThat(po.getFromDeptName()).isEqualTo("研发部");
        assertThat(po.getToUserId()).isEqualTo("1002");
        assertThat(po.getToUserName()).isEqualTo("李四");
        assertThat(po.getToDeptName()).isEqualTo("人事部");
        assertThat(po.getForwardUserId()).isEqualTo("1003");
        assertThat(po.getForwardUserName()).isEqualTo("王五");
        assertThat(po.getForwardTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getForwardOpinion()).isEqualTo("请协助办理");
        assertThat(po.getForwardStatus()).isEqualTo(0);
        assertThat(po.getHandleTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 11, 0));
        assertThat(po.getHandleResult()).isEqualTo("ok");
        assertThat(po.getKeepOriginalPermission()).isEqualTo(1);
        assertThat(po.getOriginalCanHandle()).isEqualTo(1);
        assertThat(po.getNewTaskId()).isEqualTo("task-002");
        assertThat(po.getForwardLevel()).isEqualTo(1);
        assertThat(po.getParentForwardId()).isEqualTo("fr-000");
        assertThat(po.getVariablesSnapshot()).isEqualTo("{}");
        assertThat(po.getNotifyStatus()).isEqualTo(2);
        assertThat(po.getRemark()).isEqualTo("备注");
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 9, 0));
        assertThat(po.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 9, 30));
        verifyNoMoreInteractions(forwardRecordMapper);
    }

    @Test
    @DisplayName("insert：Mapper 异常原样上抛，不吞不降级")
    void insert_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        when(forwardRecordMapper.insert(any(ForwardRecordPO.class))).thenThrow(boom);

        assertThatThrownBy(() -> adapter.insert(fullRecord()))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("isForwardTarget：两参按原顺序透传，布尔返回值不做加工")
    void isForwardTarget_should_delegate_verbatim() {
        when(forwardRecordMapper.isForwardTarget("1002", TASK_ID)).thenReturn(true);

        assertThat(adapter.isForwardTarget("1002", TASK_ID)).isTrue();
        verify(forwardRecordMapper).isForwardTarget("1002", TASK_ID);
        verifyNoMoreInteractions(forwardRecordMapper);
    }

    @Test
    @DisplayName("hasOriginalPermission：两参按原顺序透传，布尔返回值不做加工")
    void hasOriginalPermission_should_delegate_verbatim() {
        when(forwardRecordMapper.hasOriginalPermission("1001", TASK_ID)).thenReturn(false);

        assertThat(adapter.hasOriginalPermission("1001", TASK_ID)).isFalse();
        verify(forwardRecordMapper).hasOriginalPermission("1001", TASK_ID);
        verifyNoMoreInteractions(forwardRecordMapper);
    }
}