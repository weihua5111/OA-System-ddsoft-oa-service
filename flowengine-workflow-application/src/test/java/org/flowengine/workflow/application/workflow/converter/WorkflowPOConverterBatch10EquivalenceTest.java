package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.dto.ProcessTaskVO;
import org.flowengine.workflow.application.workflow.vo.InstUrgeVO;
import org.flowengine.workflow.application.workflow.vo.ProcTaskVO;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.model.task.ProcTask;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcTaskPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 第十批域映射与 PO 版等价锁定（WorkflowUrge/ProcessTask 端口化）。
 *
 * <p>逐字段对照 MapStruct 生成的 PO 版转换：toInstUrgeVOFromDomain 与
 * toInstUrgeVO(InstUrgePO) 的 6 个 ignore 集一致；toProcTaskVOFromDomain 与
 * toProcTaskVO(ProcTaskPO) 的 10 个 ignore 集一致（含 priority String→Integer
 * 转换口径）；null 入参两侧同返回 null。
 */
@DisplayName("InstUrge/ProcTask 域映射与 PO 版等价（第十批）")
@Tag("dev")
class WorkflowPOConverterBatch10EquivalenceTest {

    private static InstUrgePO fullUrgePo() {
        InstUrgePO po = new InstUrgePO();
        po.setId(7L);
        po.setInstId("INST-1");
        po.setStepId("S1");
        po.setStepName("部门审批");
        po.setFromUserId("9001");
        po.setToUserId("1001");
        po.setUserIds("1001,1002");
        po.setMessage("请尽快");
        po.setOperator("9001");
        po.setUrgeTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setTaskId("TASK-1");
        po.setDelFlag(0);
        return po;
    }

    private static InstUrge fullUrgeDomain() {
        InstUrge d = new InstUrge();
        d.setId(7L);
        d.setInstId("INST-1");
        d.setStepId("S1");
        d.setStepName("部门审批");
        d.setFromUserId("9001");
        d.setToUserId("1001");
        d.setUserIds("1001,1002");
        d.setMessage("请尽快");
        d.setOperator("9001");
        d.setUrgeTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        d.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        d.setTaskId("TASK-1");
        d.setDelFlag(0);
        return d;
    }

    private static void assertUrgeVoEquals(InstUrgeVO expected, InstUrgeVO actual) {
        assertThat(actual.getId()).isEqualTo(expected.getId());
        assertThat(actual.getUrgeId()).isEqualTo(expected.getUrgeId());
        assertThat(actual.getInstId()).isEqualTo(expected.getInstId());
        assertThat(actual.getProcId()).isEqualTo(expected.getProcId());
        assertThat(actual.getStepId()).isEqualTo(expected.getStepId());
        assertThat(actual.getUrgeUserId()).isEqualTo(expected.getUrgeUserId());
        assertThat(actual.getUrgeUserName()).isEqualTo(expected.getUrgeUserName());
        assertThat(actual.getTargetUserId()).isEqualTo(expected.getTargetUserId());
        assertThat(actual.getTargetUserName()).isEqualTo(expected.getTargetUserName());
        assertThat(actual.getMessage()).isEqualTo(expected.getMessage());
        assertThat(actual.getUrgeTime()).isEqualTo(expected.getUrgeTime());
        assertThat(actual.getCreateTime()).isEqualTo(expected.getCreateTime());
        assertThat(actual.getDelFlag()).isEqualTo(expected.getDelFlag());
    }

    @Test
    @DisplayName("InstUrge：域版与 PO 版全 13 字段逐字一致，ignore 集两侧同为 null")
    void instUrge域映射等价() {
        InstUrgeVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toInstUrgeVO(fullUrgePo());
        InstUrgeVO fromDomain = WorkflowPOConverter.INSTANCE.toInstUrgeVOFromDomain(fullUrgeDomain());

        assertUrgeVoEquals(fromPo, fromDomain);
        assertThat(fromDomain.getUrgeId()).isNull();
        assertThat(fromDomain.getProcId()).isNull();
        assertThat(fromDomain.getUrgeUserId()).isNull();
        assertThat(fromDomain.getUrgeUserName()).isNull();
        assertThat(fromDomain.getTargetUserId()).isNull();
        assertThat(fromDomain.getTargetUserName()).isNull();
    }

    @Test
    @DisplayName("InstUrge：列表版与 null 入参两侧口径一致")
    void instUrge列表与null等价() {
        List<InstUrgeVO> fromPo = WorkflowPoBaselineConverter.INSTANCE.toInstUrgeVOList(List.of(fullUrgePo()));
        List<InstUrgeVO> fromDomain = WorkflowPOConverter.INSTANCE.toInstUrgeVOListFromDomain(List.of(fullUrgeDomain()));
        assertThat(fromDomain).hasSize(1);
        assertUrgeVoEquals(fromPo.get(0), fromDomain.get(0));

        assertThat(WorkflowPOConverter.INSTANCE.toInstUrgeVOFromDomain(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toInstUrgeVOListFromDomain(null)).isNull();
    }

    private static ProcTaskPO fullTaskPo() {
        ProcTaskPO po = new ProcTaskPO();
        po.setId(1L);
        po.setTaskId("TASK-1");
        po.setTaskName("部门审批");
        po.setTaskDefKey("step1");
        po.setProcessInstanceId("INST-1");
        po.setDefinitionKey("PK");
        po.setProcInstId("INST-1");
        po.setProcDefId("PD-1");
        po.setProcDefKey("PK");
        po.setStatus(1);
        po.setTaskType("normal");
        po.setNodeType("userTask");
        po.setAssignee("1001");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setEndTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        po.setPriority("5");
        po.setBusinessKey("BK-1");
        po.setBusinessType("BT-1");
        po.setDelFlag(0);
        return po;
    }

    private static ProcTask fullTaskDomain() {
        ProcTask d = new ProcTask();
        d.setId(1L);
        d.setTaskId("TASK-1");
        d.setTaskName("部门审批");
        d.setTaskDefKey("step1");
        d.setProcessInstanceId("INST-1");
        d.setDefinitionKey("PK");
        d.setProcInstId("INST-1");
        d.setProcDefId("PD-1");
        d.setProcDefKey("PK");
        d.setStatus(1);
        d.setTaskType("normal");
        d.setNodeType("userTask");
        d.setAssignee("1001");
        d.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        d.setEndTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        d.setPriority("5");
        d.setBusinessKey("BK-1");
        d.setBusinessType("BT-1");
        d.setDelFlag(0);
        return d;
    }

    private static void assertTaskVoEquals(ProcTaskVO expected, ProcTaskVO actual) {
        assertThat(actual.getId()).isEqualTo(expected.getId());
        assertThat(actual.getTaskId()).isEqualTo(expected.getTaskId());
        assertThat(actual.getInstId()).isEqualTo(expected.getInstId());
        assertThat(actual.getProcId()).isEqualTo(expected.getProcId());
        assertThat(actual.getProcKey()).isEqualTo(expected.getProcKey());
        assertThat(actual.getTaskName()).isEqualTo(expected.getTaskName());
        assertThat(actual.getStepId()).isEqualTo(expected.getStepId());
        assertThat(actual.getStepName()).isEqualTo(expected.getStepName());
        assertThat(actual.getAssignee()).isEqualTo(expected.getAssignee());
        assertThat(actual.getAssigneeName()).isEqualTo(expected.getAssigneeName());
        assertThat(actual.getCreateTime()).isEqualTo(expected.getCreateTime());
        assertThat(actual.getStartTime()).isEqualTo(expected.getStartTime());
        assertThat(actual.getEndTime()).isEqualTo(expected.getEndTime());
        assertThat(actual.getTaskStatus()).isEqualTo(expected.getTaskStatus());
        assertThat(actual.getPriority()).isEqualTo(expected.getPriority());
        assertThat(actual.getDelegationStatus()).isEqualTo(expected.getDelegationStatus());
        assertThat(actual.getDescription()).isEqualTo(expected.getDescription());
        assertThat(actual.getDelFlag()).isEqualTo(expected.getDelFlag());
    }

    @Test
    @DisplayName("ProcTask：域版与 PO 版全 18 字段逐字一致（priority String→Integer），ignore 集两侧同为 null")
    void procTask域映射等价() {
        ProcTaskVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toProcTaskVO(fullTaskPo());
        ProcTaskVO fromDomain = WorkflowPOConverter.INSTANCE.toProcTaskVOFromDomain(fullTaskDomain());

        assertTaskVoEquals(fromPo, fromDomain);
        assertThat(fromDomain.getPriority()).isEqualTo(5);
        assertThat(fromDomain.getInstId()).isNull();
        assertThat(fromDomain.getProcId()).isNull();
        assertThat(fromDomain.getProcKey()).isNull();
        assertThat(fromDomain.getStepId()).isNull();
        assertThat(fromDomain.getStepName()).isNull();
        assertThat(fromDomain.getAssigneeName()).isNull();
        assertThat(fromDomain.getStartTime()).isNull();
        assertThat(fromDomain.getTaskStatus()).isNull();
        assertThat(fromDomain.getDelegationStatus()).isNull();
        assertThat(fromDomain.getDescription()).isNull();
    }

    @Test
    @DisplayName("ProcTask：priority 为 null 两侧同 null；列表版与 null 入参口径一致")
    void procTask空值与列表等价() {
        ProcTaskPO po = fullTaskPo();
        po.setPriority(null);
        ProcTask d = fullTaskDomain();
        d.setPriority(null);
        assertTaskVoEquals(WorkflowPoBaselineConverter.INSTANCE.toProcTaskVO(po),
                WorkflowPOConverter.INSTANCE.toProcTaskVOFromDomain(d));
        assertThat(WorkflowPOConverter.INSTANCE.toProcTaskVOFromDomain(d).getPriority()).isNull();

        List<ProcTaskVO> fromPo = WorkflowPoBaselineConverter.INSTANCE.toProcTaskVOList(List.of(fullTaskPo()));
        List<ProcTaskVO> fromDomain = WorkflowPOConverter.INSTANCE.toProcTaskVOListFromDomain(List.of(fullTaskDomain()));
        assertThat(fromDomain).hasSize(1);
        assertTaskVoEquals(fromPo.get(0), fromDomain.get(0));

        assertThat(WorkflowPOConverter.INSTANCE.toProcTaskVOFromDomain(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toProcTaskVOListFromDomain(null)).isNull();
    }
}