package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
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
 * {@link InstStepQueryRepositoryAdapter} 第二批相关方法的委托契约测试
 * （AD-002 第二批，TaskExecutionService 注入端口化）。
 *
 * <p>钉死：insertIfAbsent 走 insertIfAbsent 自定义 SQL（显式列集 + ON CONFLICT DO NOTHING）、
 * 领域模型 → PO 逐字段互转不丢字段；findOneByInstIdAndStepId 底层即
 * selectByInstIdAndStepId（del_flag 过滤 + ORDER BY sort_no 的单行查询），
 * 未命中返回 null（存在性检查口径）；WithFormData 变体原未命中 NPE，现已补齐等价 null 防护；不吞异常。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstStepQueryRepositoryAdapter 第二批委托契约")
@Tag("dev")
class InstStepQueryRepositoryAdapterTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";

    @Mock
    private InstStepMapper instStepMapper;

    @InjectMocks
    private InstStepQueryRepositoryAdapter adapter;

    @Test
    @DisplayName("insertIfAbsent：走 insertIfAbsent 自定义 SQL，逐字段转 PO 不丢字段")
    void insertIfAbsent_should_delegate_and_map_all_fields() {
        InstStep step = new InstStep();
        step.setStepInstanceId("si-001");
        step.setInstId(INST_ID);
        step.setProcId("leaveProcess");
        step.setStepId(STEP_ID);
        step.setStepName(STEP_ID);
        step.setSortNo(1);
        step.setReceiveTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        step.setDealTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        step.setDealUser("1001");
        step.setDelFlag(0);
        when(instStepMapper.insertIfAbsent(any(InstStepPO.class))).thenReturn(1);

        int affected = adapter.insertIfAbsent(step);

        assertThat(affected).isEqualTo(1);
        ArgumentCaptor<InstStepPO> captor = ArgumentCaptor.forClass(InstStepPO.class);
        verify(instStepMapper).insertIfAbsent(captor.capture());
        InstStepPO po = captor.getValue();
        assertThat(po.getStepInstanceId()).isEqualTo("si-001");
        assertThat(po.getInstId()).isEqualTo(INST_ID);
        assertThat(po.getProcId()).isEqualTo("leaveProcess");
        assertThat(po.getStepId()).isEqualTo(STEP_ID);
        assertThat(po.getStepName()).isEqualTo(STEP_ID);
        assertThat(po.getSortNo()).isEqualTo(1);
        assertThat(po.getReceiveTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getDealTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0));
        assertThat(po.getDealUser()).isEqualTo("1001");
        assertThat(po.getDelFlag()).isEqualTo(0);
        verifyNoMoreInteractions(instStepMapper);
    }

    @Test
    @DisplayName("insertIfAbsent：并发重复返回 0 原样透传；Mapper 异常原样上抛")
    void insertIfAbsent_should_pass_zero_and_propagate_exception() {
        when(instStepMapper.insertIfAbsent(any(InstStepPO.class))).thenReturn(0);
        assertThat(adapter.insertIfAbsent(new InstStep())).isEqualTo(0);

        RuntimeException boom = new RuntimeException("db down");
        when(instStepMapper.insertIfAbsent(any(InstStepPO.class))).thenThrow(boom);
        assertThatThrownBy(() -> adapter.insertIfAbsent(new InstStep()))
                .isSameAs(boom);
    }

    @Test
    @DisplayName("findOneByInstIdAndStepId：底层即 selectByInstIdAndStepId 单行查询，逐字段转换")
    void findOneByInstIdAndStepId_should_delegate_to_single_row_select() {
        InstStepPO po = new InstStepPO();
        po.setInstId(INST_ID);
        po.setStepId(STEP_ID);
        po.setDealUser("1001");
        when(instStepMapper.selectByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(po);

        InstStep found = adapter.findOneByInstIdAndStepId(INST_ID, STEP_ID);

        assertThat(found).isNotNull();
        assertThat(found.getInstId()).isEqualTo(INST_ID);
        assertThat(found.getStepId()).isEqualTo(STEP_ID);
        assertThat(found.getDealUser()).isEqualTo("1001");
        verify(instStepMapper).selectByInstIdAndStepId(INST_ID, STEP_ID);
        verifyNoMoreInteractions(instStepMapper);
    }

    @Test
    @DisplayName("findOneByInstIdAndStepId：无该步骤记录返回 null（存在性判断口径，不得 NPE）")
    void findOneByInstIdAndStepId_should_return_null_when_missing() {
        when(instStepMapper.selectByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(null);

        assertThat(adapter.findOneByInstIdAndStepId(INST_ID, STEP_ID)).isNull();
    }

    @Test
    @DisplayName("findOneByInstIdAndStepIdWithFormData：未命中返回 null 而非 NPE（存量缺陷修复锁定）")
    void findOneByInstIdAndStepIdWithFormData_should_return_null_when_missing() {
        when(instStepMapper.selectByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(null);

        assertThat(adapter.findOneByInstIdAndStepIdWithFormData(INST_ID, STEP_ID)).isNull();
        verify(instStepMapper).selectByInstIdAndStepId(INST_ID, STEP_ID);
        verifyNoMoreInteractions(instStepMapper);
    }

    @Test
    @DisplayName("findOneByInstIdAndStepIdWithFormData：命中时逐字段转换并携带 form_data")
    void findOneByInstIdAndStepIdWithFormData_should_map_form_data() {
        InstStepPO po = new InstStepPO();
        po.setInstId(INST_ID);
        po.setStepId(STEP_ID);
        po.setFormData("{\"amount\":100}");
        when(instStepMapper.selectByInstIdAndStepId(INST_ID, STEP_ID)).thenReturn(po);

        InstStep found = adapter.findOneByInstIdAndStepIdWithFormData(INST_ID, STEP_ID);

        assertThat(found).isNotNull();
        assertThat(found.getInstId()).isEqualTo(INST_ID);
        assertThat(found.getStepId()).isEqualTo(STEP_ID);
        assertThat(found.getFormData()).isEqualTo("{\"amount\":100}");
    }
}