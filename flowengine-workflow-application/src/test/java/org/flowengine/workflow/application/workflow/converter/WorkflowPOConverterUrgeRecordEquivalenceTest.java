package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.vo.UrgeRecordVO;
import org.flowengine.workflow.domain.model.instance.WfUrgeRecord;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgeRecordPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 催办记录 领域模型→VO 与 MapStruct 生成 PO→VO 的映射等价核验
 * （AD-002 第七批，UrgeApplicationService 注入端口化）。
 *
 * <p>逐字段差分：同一组值分别走 {@code toUrgeRecordVO(WfUrgeRecordPO)}（生成代码）
 * 与 {@code toUrgeRecordVOFromDomain(WfUrgeRecord)}（手写 default），
 * VO 全部 15 个字段必须逐一相等——setter 集不得多映射也不得漏映射
 * （urgeId/message/updateTime 两侧恒 null；urgeType 非数字码两侧同收敛为 null）。
 */
@DisplayName("WorkflowPOConverter 催办记录域映射等价（第七批）")
@Tag("dev")
class WorkflowPOConverterUrgeRecordEquivalenceTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 11, 30);

    private static WfUrgeRecordPO po(String urgeType) {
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
        po.setUrgeType(urgeType);
        po.setUrgeRemark("请尽快");
        po.setUrgeTime(T1);
        po.setResultCode("SUCCESS");
        po.setResultMsg("催办成功");
        po.setNotifyId("notify-001");
        po.setCreateTime(T2);
        po.setTenantId(7L);
        po.setDelFlag(0);
        return po;
    }

    private static WfUrgeRecord domain(String urgeType) {
        return WfUrgeRecord.builder()
                .id(9L)
                .recordId("rec-001")
                .instId("inst-001")
                .procId("proc-001")
                .procKey("leaveProcess")
                .stepId("step-001")
                .stepName("部门审批")
                .taskId("task-001")
                .urgeUserId("1001")
                .urgeUserName("张三")
                .targetUserId("2001")
                .targetUserName("李四")
                .urgeType(urgeType)
                .urgeRemark("请尽快")
                .urgeTime(T1)
                .resultCode("SUCCESS")
                .resultMsg("催办成功")
                .notifyId("notify-001")
                .createTime(T2)
                .tenantId(7L)
                .delFlag(0)
                .build();
    }

    private static void assertAllFieldsEqual(UrgeRecordVO expected, UrgeRecordVO actual) {
        assertThat(actual.getId()).isEqualTo(expected.getId());
        assertThat(actual.getUrgeId()).isEqualTo(expected.getUrgeId());
        assertThat(actual.getInstId()).isEqualTo(expected.getInstId());
        assertThat(actual.getProcId()).isEqualTo(expected.getProcId());
        assertThat(actual.getProcKey()).isEqualTo(expected.getProcKey());
        assertThat(actual.getUrgeUserId()).isEqualTo(expected.getUrgeUserId());
        assertThat(actual.getUrgeUserName()).isEqualTo(expected.getUrgeUserName());
        assertThat(actual.getTargetUserId()).isEqualTo(expected.getTargetUserId());
        assertThat(actual.getTargetUserName()).isEqualTo(expected.getTargetUserName());
        assertThat(actual.getMessage()).isEqualTo(expected.getMessage());
        assertThat(actual.getUrgeType()).isEqualTo(expected.getUrgeType());
        assertThat(actual.getUrgeTime()).isEqualTo(expected.getUrgeTime());
        assertThat(actual.getCreateTime()).isEqualTo(expected.getCreateTime());
        assertThat(actual.getUpdateTime()).isEqualTo(expected.getUpdateTime());
        assertThat(actual.getDelFlag()).isEqualTo(expected.getDelFlag());
    }

    @Test
    @DisplayName("全字段等价：非数字 urgeType（SINGLE）两侧同收敛为 null，忽略字段两侧恒 null")
    void 全字段等价非数字类型() {
        UrgeRecordVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toUrgeRecordVO(po("SINGLE"));
        UrgeRecordVO fromDomain = WorkflowPOConverter.INSTANCE.toUrgeRecordVOFromDomain(domain("SINGLE"));

        assertAllFieldsEqual(fromPo, fromDomain);
        assertThat(fromDomain.getUrgeType()).isNull();
        assertThat(fromDomain.getUrgeId()).isNull();
        assertThat(fromDomain.getMessage()).isNull();
        assertThat(fromDomain.getUpdateTime()).isNull();
        assertThat(fromDomain.getId()).isEqualTo(9L);
        assertThat(fromDomain.getUrgeTime()).isEqualTo(T1);
        assertThat(fromDomain.getCreateTime()).isEqualTo(T2);
    }

    @Test
    @DisplayName("数字 urgeType 两侧同值转换（stringStatusToInteger 同一口径）")
    void 数字类型同值转换() {
        UrgeRecordVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toUrgeRecordVO(po("3"));
        UrgeRecordVO fromDomain = WorkflowPOConverter.INSTANCE.toUrgeRecordVOFromDomain(domain("3"));

        assertAllFieldsEqual(fromPo, fromDomain);
        assertThat(fromDomain.getUrgeType()).isEqualTo(3);
    }

    @Test
    @DisplayName("null urgeType 两侧都为 null；全 null 字段行两侧等价")
    void null字段等价() {
        UrgeRecordVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toUrgeRecordVO(po(null));
        UrgeRecordVO fromDomain = WorkflowPOConverter.INSTANCE.toUrgeRecordVOFromDomain(domain(null));
        assertAllFieldsEqual(fromPo, fromDomain);
        assertThat(fromDomain.getUrgeType()).isNull();

        UrgeRecordVO emptyPo = WorkflowPoBaselineConverter.INSTANCE.toUrgeRecordVO(new WfUrgeRecordPO());
        UrgeRecordVO emptyDomain = WorkflowPOConverter.INSTANCE.toUrgeRecordVOFromDomain(new WfUrgeRecord());
        assertAllFieldsEqual(emptyPo, emptyDomain);
    }

    @Test
    @DisplayName("null 入参返回 null；列表 null 返回 null；列表含 null 元素口径一致")
    void null入参与列表口径() {
        assertThat(WorkflowPOConverter.INSTANCE.toUrgeRecordVOFromDomain(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toUrgeRecordVOListFromDomain(null)).isNull();

        List<UrgeRecordVO> fromPo = WorkflowPoBaselineConverter.INSTANCE.toUrgeRecordVOList(
                Arrays.asList(po("ALL"), null));
        List<UrgeRecordVO> fromDomain = WorkflowPOConverter.INSTANCE.toUrgeRecordVOListFromDomain(
                Arrays.asList(domain("ALL"), null));

        assertThat(fromDomain).hasSize(2);
        assertAllFieldsEqual(fromPo.get(0), fromDomain.get(0));
        assertThat(fromDomain.get(1)).isNull();
    }
}