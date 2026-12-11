package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstTimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstTimingSubmitPO;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstTimingSubmitRepositoryAdapter} 第七批新增方法的委托契约测试
 * （TimingSubmitApiService 注入端口化）。
 *
 * <p>钉死：findByTaskId 自定义 SQL 原样转发 + 17 字段全量转领域模型（含 updateTime）、
 * insert 全字段转 PO（与 toDomain 互为镜像）且 ASSIGN_ID 主键回写入参、
 * updateStatus 两参薄委托。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstTimingSubmitRepositoryAdapter 委托契约（第七批）")
@Tag("dev")
class InstTimingSubmitRepositoryAdapterBatch7Test {

    @Mock
    private InstTimingSubmitMapper instTimingSubmitMapper;

    @InjectMocks
    private InstTimingSubmitRepositoryAdapter adapter;

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 11, 30);

    private static InstTimingSubmitPO fullPo() {
        InstTimingSubmitPO po = new InstTimingSubmitPO();
        po.setId(9L);
        po.setInstId("inst-001");
        po.setProcId("proc-001");
        po.setStepId("step-001");
        po.setStepInstanceId("si-001");
        po.setSubmitTime(T1);
        po.setTaskId("task-001");
        po.setSubmitUser("1001");
        po.setStatus(0);
        po.setFormData("{\"k\":1}");
        po.setRemark("同意");
        po.setTenantId(7L);
        po.setCreateBy("1001");
        po.setCreateTime(T1);
        po.setUpdateBy("1002");
        po.setUpdateTime(T2);
        po.setDelFlag(0);
        return po;
    }

    @Test
    @DisplayName("findByTaskId：自定义 SQL 原样转发，17 字段全量转领域模型（含 updateTime）")
    void findByTaskId全字段转领域模型() {
        when(instTimingSubmitMapper.selectByTaskId("task-001")).thenReturn(fullPo());

        InstTimingSubmit row = adapter.findByTaskId("task-001");

        assertThat(row.getId()).isEqualTo(9L);
        assertThat(row.getInstId()).isEqualTo("inst-001");
        assertThat(row.getProcId()).isEqualTo("proc-001");
        assertThat(row.getStepId()).isEqualTo("step-001");
        assertThat(row.getStepInstanceId()).isEqualTo("si-001");
        assertThat(row.getSubmitTime()).isEqualTo(T1);
        assertThat(row.getTaskId()).isEqualTo("task-001");
        assertThat(row.getSubmitUser()).isEqualTo("1001");
        assertThat(row.getStatus()).isZero();
        assertThat(row.getFormData()).isEqualTo("{\"k\":1}");
        assertThat(row.getRemark()).isEqualTo("同意");
        assertThat(row.getTenantId()).isEqualTo(7L);
        assertThat(row.getCreateBy()).isEqualTo("1001");
        assertThat(row.getCreateTime()).isEqualTo(T1);
        assertThat(row.getUpdateBy()).isEqualTo("1002");
        assertThat(row.getUpdateTime()).isEqualTo(T2);
        assertThat(row.getDelFlag()).isZero();
        verify(instTimingSubmitMapper).selectByTaskId("task-001");
        verifyNoMoreInteractions(instTimingSubmitMapper);
    }

    @Test
    @DisplayName("findByTaskId：未命中返回 null（不做兜底替换）")
    void findByTaskId未命中返回null() {
        when(instTimingSubmitMapper.selectByTaskId("task-x")).thenReturn(null);

        assertThat(adapter.findByTaskId("task-x")).isNull();
    }

    @Test
    @DisplayName("insert：全字段转 PO（17 列镜像）且生成主键回写入参领域对象")
    void insert全字段转PO并回写主键() {
        InstTimingSubmit row = InstTimingSubmit.builder()
                .id(9L)
                .instId("inst-001")
                .procId("proc-001")
                .stepId("step-001")
                .stepInstanceId("si-001")
                .submitTime(T1)
                .taskId("task-001")
                .submitUser("1001")
                .status(0)
                .formData("{\"k\":1}")
                .remark("同意")
                .tenantId(7L)
                .createBy("1001")
                .createTime(T1)
                .updateBy("1002")
                .updateTime(T2)
                .delFlag(0)
                .build();
        when(instTimingSubmitMapper.insert(any(InstTimingSubmitPO.class))).thenAnswer(inv -> {
            InstTimingSubmitPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });

        assertThat(adapter.insert(row)).isEqualTo(1);
        assertThat(row.getId()).isEqualTo(99L);

        ArgumentCaptor<InstTimingSubmitPO> captor = ArgumentCaptor.forClass(InstTimingSubmitPO.class);
        verify(instTimingSubmitMapper).insert(captor.capture());
        InstTimingSubmitPO po = captor.getValue();
        assertThat(po.getId()).isEqualTo(99L);
        assertThat(po.getInstId()).isEqualTo("inst-001");
        assertThat(po.getProcId()).isEqualTo("proc-001");
        assertThat(po.getStepId()).isEqualTo("step-001");
        assertThat(po.getStepInstanceId()).isEqualTo("si-001");
        assertThat(po.getSubmitTime()).isEqualTo(T1);
        assertThat(po.getTaskId()).isEqualTo("task-001");
        assertThat(po.getSubmitUser()).isEqualTo("1001");
        assertThat(po.getStatus()).isZero();
        assertThat(po.getFormData()).isEqualTo("{\"k\":1}");
        assertThat(po.getRemark()).isEqualTo("同意");
        assertThat(po.getTenantId()).isEqualTo(7L);
        assertThat(po.getCreateBy()).isEqualTo("1001");
        assertThat(po.getCreateTime()).isEqualTo(T1);
        assertThat(po.getUpdateBy()).isEqualTo("1002");
        assertThat(po.getUpdateTime()).isEqualTo(T2);
        assertThat(po.getDelFlag()).isZero();
        verifyNoMoreInteractions(instTimingSubmitMapper);
    }

    @Test
    @DisplayName("insert：调用方未置的列保持 null（MP 仅插非 null 列口径）")
    void insert未置列保持null() {
        InstTimingSubmit row = new InstTimingSubmit();
        row.setInstId("inst-001");
        row.setStatus(0);
        when(instTimingSubmitMapper.insert(any(InstTimingSubmitPO.class))).thenReturn(1);

        adapter.insert(row);

        ArgumentCaptor<InstTimingSubmitPO> captor = ArgumentCaptor.forClass(InstTimingSubmitPO.class);
        verify(instTimingSubmitMapper).insert(captor.capture());
        InstTimingSubmitPO po = captor.getValue();
        assertThat(po.getInstId()).isEqualTo("inst-001");
        assertThat(po.getStatus()).isZero();
        assertThat(po.getId()).isNull();
        assertThat(po.getProcId()).isNull();
        assertThat(po.getStepInstanceId()).isNull();
        assertThat(po.getFormData()).isNull();
        assertThat(po.getTenantId()).isNull();
        assertThat(po.getUpdateBy()).isNull();
        assertThat(po.getUpdateTime()).isNull();
        assertThat(po.getDelFlag()).isNull();
    }

    @Test
    @DisplayName("updateStatus：两参原样转交，影响行数不做加工")
    void updateStatus薄委托() {
        when(instTimingSubmitMapper.updateStatus(9L, 2)).thenReturn(1);

        assertThat(adapter.updateStatus(9L, 2)).isEqualTo(1);
        verify(instTimingSubmitMapper).updateStatus(9L, 2);
        verifyNoMoreInteractions(instTimingSubmitMapper);
    }
}