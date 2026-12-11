package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.enums.UrgeResultEnum;
import org.flowengine.workflow.domain.model.instance.WfUrgeRecord;
import org.flowengine.workflow.domain.model.urge.UrgeRecord;
import org.flowengine.workflow.infrastructure.service.UrgeInfraService;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgeRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgeRecordPO;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link WfUrgeRecordRepositoryAdapter} 第七批新增方法的委托契约测试
 * （UrgeApplicationService 注入端口化）。
 *
 * <p>钉死：urgeAllUsers 十参 / urgeSingleUser 十一参顺序逐字薄委托 UrgeInfraService
 * （Redis 限流与落库逻辑留在其内）、记录查询 21 字段全量转领域模型、null 原样透传。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WfUrgeRecordRepositoryAdapter 委托契约（第七批）")
@Tag("dev")
class WfUrgeRecordRepositoryAdapterBatch7Test {

    @Mock
    private WfUrgeRecordMapper wfUrgeRecordMapper;
    @Mock
    private UrgeInfraService urgeInfraService;

    @InjectMocks
    private WfUrgeRecordRepositoryAdapter adapter;

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0);

    private static WfUrgeRecordPO fullPo() {
        WfUrgeRecordPO po = new WfUrgeRecordPO();
        po.setId(9L);
        po.setRecordId("rec-001");
        po.setInstId("inst-001");
        po.setProcId("proc-001");
        po.setProcKey("leaveProcess");
        po.setStepId("step-001");
        po.setStepName("部门审批");
        po.setTaskId("task-001");
        po.setUrgeUserId("1001");
        po.setUrgeUserName("张三");
        po.setTargetUserId("2001");
        po.setTargetUserName("李四");
        po.setUrgeType("SINGLE");
        po.setUrgeRemark("请尽快");
        po.setUrgeTime(T1);
        po.setResultCode("SUCCESS");
        po.setResultMsg("催办成功");
        po.setNotifyId("notify-001");
        po.setCreateTime(T1);
        po.setTenantId(7L);
        po.setDelFlag(0);
        return po;
    }

    @Test
    @DisplayName("urgeAllUsers：十参顺序逐字薄委托，结果列表原样透传")
    void urgeAllUsers十参薄委托() {
        List<String> ids = List.of("2001", "2002");
        List<String> names = List.of("李四", "王五");
        List<UrgeRecord> results = List.of(new UrgeRecord("2001", "李四", UrgeResultEnum.SUCCESS, "催办成功"));
        when(urgeInfraService.urgeAllUsers("inst-001", "proc-001", "leaveProcess",
                "step-001", "部门审批", "task-001", "1001", "张三", ids, names)).thenReturn(results);

        assertThat(adapter.urgeAllUsers("inst-001", "proc-001", "leaveProcess",
                "step-001", "部门审批", "task-001", "1001", "张三", ids, names)).isSameAs(results);
        verify(urgeInfraService).urgeAllUsers("inst-001", "proc-001", "leaveProcess",
                "step-001", "部门审批", "task-001", "1001", "张三", ids, names);
        verifyNoMoreInteractions(urgeInfraService);
    }

    @Test
    @DisplayName("urgeSingleUser：十一参顺序逐字薄委托（remark 可为 null），结果原样透传")
    void urgeSingleUser十一参薄委托() {
        UrgeRecord result = new UrgeRecord("2001", "李四", UrgeResultEnum.SKIPPED, "催办间隔限制，请2分钟后重试");
        when(urgeInfraService.urgeSingleUser("inst-001", "proc-001", "leaveProcess",
                "step-001", "部门审批", "task-001", "1001", "张三", "2001", "李四", null)).thenReturn(result);

        assertThat(adapter.urgeSingleUser("inst-001", "proc-001", "leaveProcess",
                "step-001", "部门审批", "task-001", "1001", "张三", "2001", "李四", null)).isSameAs(result);
        verify(urgeInfraService).urgeSingleUser("inst-001", "proc-001", "leaveProcess",
                "step-001", "部门审批", "task-001", "1001", "张三", "2001", "李四", null);
        verifyNoMoreInteractions(urgeInfraService);
    }

    @Test
    @DisplayName("findByInstId：经 UrgeInfraService 转发，21 字段全量转领域模型")
    void findByInstId全字段转领域模型() {
        when(urgeInfraService.getUrgeRecords("inst-001")).thenReturn(List.of(fullPo()));

        List<WfUrgeRecord> rows = adapter.findByInstId("inst-001");

        assertThat(rows).hasSize(1);
        WfUrgeRecord row = rows.get(0);
        assertThat(row.getId()).isEqualTo(9L);
        assertThat(row.getRecordId()).isEqualTo("rec-001");
        assertThat(row.getInstId()).isEqualTo("inst-001");
        assertThat(row.getProcId()).isEqualTo("proc-001");
        assertThat(row.getProcKey()).isEqualTo("leaveProcess");
        assertThat(row.getStepId()).isEqualTo("step-001");
        assertThat(row.getStepName()).isEqualTo("部门审批");
        assertThat(row.getTaskId()).isEqualTo("task-001");
        assertThat(row.getUrgeUserId()).isEqualTo("1001");
        assertThat(row.getUrgeUserName()).isEqualTo("张三");
        assertThat(row.getTargetUserId()).isEqualTo("2001");
        assertThat(row.getTargetUserName()).isEqualTo("李四");
        assertThat(row.getUrgeType()).isEqualTo("SINGLE");
        assertThat(row.getUrgeRemark()).isEqualTo("请尽快");
        assertThat(row.getUrgeTime()).isEqualTo(T1);
        assertThat(row.getResultCode()).isEqualTo("SUCCESS");
        assertThat(row.getResultMsg()).isEqualTo("催办成功");
        assertThat(row.getNotifyId()).isEqualTo("notify-001");
        assertThat(row.getCreateTime()).isEqualTo(T1);
        assertThat(row.getTenantId()).isEqualTo(7L);
        assertThat(row.getDelFlag()).isZero();
        verify(urgeInfraService).getUrgeRecords("inst-001");
        verifyNoMoreInteractions(urgeInfraService);
    }

    @Test
    @DisplayName("findByInstId：实现返回 null 时原样透传（不做兜底替换）")
    void findByInstId_null透传() {
        when(urgeInfraService.getUrgeRecords("inst-x")).thenReturn(null);

        assertThat(adapter.findByInstId("inst-x")).isNull();
    }

    @Test
    @DisplayName("findRecentByInstId：limit 原样转交，逐行转领域模型")
    void findRecentByInstId_limit转交() {
        when(urgeInfraService.getRecentUrgeRecords("inst-001", 5)).thenReturn(List.of(fullPo()));

        List<WfUrgeRecord> rows = adapter.findRecentByInstId("inst-001", 5);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getRecordId()).isEqualTo("rec-001");
        verify(urgeInfraService).getRecentUrgeRecords("inst-001", 5);
        verifyNoMoreInteractions(urgeInfraService);
    }
}