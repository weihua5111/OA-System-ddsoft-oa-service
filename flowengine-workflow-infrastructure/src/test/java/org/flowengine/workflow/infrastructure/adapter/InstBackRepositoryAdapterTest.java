package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.InstBack;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstBackRepositoryAdapter} 的委托契约测试（AD-002 第二批）。
 *
 * <p>钉死三件事：参数原样透传（取数口径由 Mapper 既有方法承载）、
 * PO → 领域模型逐字段互转不丢字段、不吞异常 / null 列表原样返回 null。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstBackRepositoryAdapter 委托契约")
@Tag("dev")
class InstBackRepositoryAdapterTest {

    private static final String INST_ID = "inst-001";

    @Mock
    private InstBackMapper instBackMapper;

    @InjectMocks
    private InstBackRepositoryAdapter adapter;

    private static InstBackPO fullPO() {
        InstBackPO po = new InstBackPO();
        po.setId(9L);
        po.setInstId(INST_ID);
        po.setFromStepId("step-002");
        po.setFromStepName("部门审批");
        po.setFromUserId("1001");
        po.setToStepId("step-001");
        po.setToStepName("申请");
        po.setToUserId("1002");
        po.setBackTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        po.setToTaskId("task-001");
        po.setOpinion("材料不全");
        po.setBackType(1);
        po.setFromUserName("张三");
        po.setToUserName("李四");
        po.setCreateTime(LocalDateTime.of(2026, 12, 12, 9, 0));
        return po;
    }

    @Test
    @DisplayName("findByInstId：委托 selectByInstId，逐字段转换不丢字段")
    void findByInstId_should_delegate_and_map_all_fields() {
        when(instBackMapper.selectByInstId(INST_ID)).thenReturn(List.of(fullPO()));

        List<InstBack> records = adapter.findByInstId(INST_ID);

        assertThat(records).hasSize(1);
        InstBack back = records.get(0);
        assertThat(back.getId()).isEqualTo(9L);
        assertThat(back.getInstId()).isEqualTo(INST_ID);
        assertThat(back.getFromStepId()).isEqualTo("step-002");
        assertThat(back.getFromStepName()).isEqualTo("部门审批");
        assertThat(back.getFromUserId()).isEqualTo("1001");
        assertThat(back.getToStepId()).isEqualTo("step-001");
        assertThat(back.getToStepName()).isEqualTo("申请");
        assertThat(back.getToUserId()).isEqualTo("1002");
        assertThat(back.getBackTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(back.getToTaskId()).isEqualTo("task-001");
        assertThat(back.getOpinion()).isEqualTo("材料不全");
        assertThat(back.getBackType()).isEqualTo(1);
        assertThat(back.getFromUserName()).isEqualTo("张三");
        assertThat(back.getToUserName()).isEqualTo("李四");
        assertThat(back.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 9, 0));
        verify(instBackMapper).selectByInstId(INST_ID);
        verifyNoMoreInteractions(instBackMapper);
    }

    @Test
    @DisplayName("findByInstId：Mapper 返回 null 时原样返回 null，不做兜底替换")
    void findByInstId_should_return_null_when_mapper_returns_null() {
        when(instBackMapper.selectByInstId(INST_ID)).thenReturn(null);

        assertThat(adapter.findByInstId(INST_ID)).isNull();
    }

    @Test
    @DisplayName("findByInstId：Mapper 异常原样上抛，不吞不降级")
    void findByInstId_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        when(instBackMapper.selectByInstId(INST_ID)).thenThrow(boom);

        assertThatThrownBy(() -> adapter.findByInstId(INST_ID))
                .isSameAs(boom);
    }
}