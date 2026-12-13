package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.vo.InstBackVO;
import org.flowengine.workflow.application.workflow.vo.InstCCVO;
import org.flowengine.workflow.domain.model.instance.InstBack;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * WorkflowPOConverter 第十五批 FromDomain 增量方法等价测试。
 *
 * <p>ProcessOperationService 退回历史 / 抄送三查询从 Mapper 直连改接端口后，
 * VO 出参必须与 MapStruct 生成的 PO 版逐字段一致。本测试用「同一行数据的 PO 形态与
 * 领域形态」分别过两条转换链，断言 VO 全等（@Data equals 覆盖全部字段），
 * 并钉住 ignore 目标与 null 列表口径。测试仅存在于验证目的，主代码不反向依赖 PO。
 */
@DisplayName("WorkflowPOConverter FromDomain 与 PO 版 VO 等价（第十五批）")
@Tag("dev")
class WorkflowPOConverterBatch15Test {

    private static InstBackPO backPo() {
        InstBackPO po = new InstBackPO();
        po.setId(7L);
        po.setInstId("inst-1");
        po.setFromStepId("step-cur");
        po.setFromStepName("部门审批");
        po.setFromUserId("u-1");
        po.setToStepId("step-prev");
        po.setToStepName("发起");
        po.setToUserId("u-2");
        po.setBackTime(LocalDateTime.of(2026, 12, 3, 8, 0, 0));
        po.setToTaskId("task-9");
        po.setOpinion("材料不全");
        po.setBackType(1);
        po.setFromUserName("张三");
        po.setToUserName("李四");
        po.setCreateTime(LocalDateTime.of(2026, 12, 3, 8, 0, 1));
        return po;
    }

    /** 与 InstBackRepositoryAdapter#convertToDomain 同口径的领域行（全 15 字段）。 */
    private static InstBack backDomain() {
        InstBack d = new InstBack();
        d.setId(7L);
        d.setInstId("inst-1");
        d.setFromStepId("step-cur");
        d.setFromStepName("部门审批");
        d.setFromUserId("u-1");
        d.setToStepId("step-prev");
        d.setToStepName("发起");
        d.setToUserId("u-2");
        d.setBackTime(LocalDateTime.of(2026, 12, 3, 8, 0, 0));
        d.setToTaskId("task-9");
        d.setOpinion("材料不全");
        d.setBackType(1);
        d.setFromUserName("张三");
        d.setToUserName("李四");
        d.setCreateTime(LocalDateTime.of(2026, 12, 3, 8, 0, 1));
        return d;
    }

    private static InstCCPO ccPo() {
        InstCCPO po = new InstCCPO();
        po.setId(11L);
        po.setInstId("inst-1");
        po.setStepId("step-1");
        po.setStepName("部门审批");
        po.setTaskId("task-1");
        po.setCcFormUserId("u-1");
        po.setCcToUserId("u-2");
        po.setCcUserId("u-2");
        po.setOperator("u-1");
        po.setOpinion("抄送说明");
        po.setCcTime(LocalDateTime.of(2026, 12, 5, 9, 0, 0));
        po.setCreateTime(LocalDateTime.of(2026, 12, 5, 9, 0, 1));
        po.setReadStatus(0);
        po.setReadTime(LocalDateTime.of(2026, 12, 5, 10, 0, 0));
        po.setDelFlag(0);
        po.setProcName("请假流程");
        po.setTitle("出差申请单");
        po.setStarterId("u-1");
        po.setStarterName("张三");
        po.setUrgency("high");
        po.setProcId("leave:1:dep");
        return po;
    }

    /** 与 InstCcRepositoryAdapter#toDomain 同口径的领域行（全 21 字段，builder 序一致）。 */
    private static InstCc ccDomain() {
        return InstCc.builder()
                .id(11L)
                .instId("inst-1")
                .stepId("step-1")
                .stepName("部门审批")
                .taskId("task-1")
                .ccFormUserId("u-1")
                .ccToUserId("u-2")
                .ccUserId("u-2")
                .operator("u-1")
                .opinion("抄送说明")
                .ccTime(LocalDateTime.of(2026, 12, 5, 9, 0, 0))
                .createTime(LocalDateTime.of(2026, 12, 5, 9, 0, 1))
                .readStatus(0)
                .readTime(LocalDateTime.of(2026, 12, 5, 10, 0, 0))
                .delFlag(0)
                .procName("请假流程")
                .title("出差申请单")
                .starterId("u-1")
                .starterName("张三")
                .urgency("high")
                .procId("leave:1:dep")
                .build();
    }

    @Test
    @DisplayName("退回历史：FromDomain 版与 MapStruct PO 版产出 VO 全字段相等（含 7 个 ignore 目标）")
    void 退回历史VO等价() {
        List<InstBackVO> viaPo = WorkflowPoBaselineConverter.INSTANCE.toInstBackVOList(List.of(backPo()));
        List<InstBackVO> viaDomain = WorkflowPOConverter.INSTANCE.toInstBackVOListFromDomain(List.of(backDomain()));

        assertThat(viaDomain).isEqualTo(viaPo);
        assertThat(viaPo.get(0).getCreateTime()).isNull();
        assertThat(viaPo.get(0).getBackTime()).isEqualTo(LocalDateTime.of(2026, 12, 3, 8, 0, 0));
        assertThat(viaPo.get(0).getOpinion()).isEqualTo("材料不全");
    }

    @Test
    @DisplayName("抄送三查询共用转换：FromDomain 版与 PO 版产出 VO 全字段相等（含 4 个 ignore 目标）")
    void 抄送VO等价() {
        List<InstCCVO> viaPo = WorkflowPoBaselineConverter.INSTANCE.toInstCCVOList(List.of(ccPo()));
        List<InstCCVO> viaDomain = WorkflowPOConverter.INSTANCE.toInstCCVOListFromDomain(List.of(ccDomain()));

        assertThat(viaDomain).isEqualTo(viaPo);
        assertThat(viaPo.get(0).getCcId()).isNull();
        assertThat(viaPo.get(0).getProcId()).isNull();
        assertThat(viaPo.get(0).getCcUserName()).isNull();
        assertThat(viaPo.get(0).getIsRead()).isNull();
    }

    @Test
    @DisplayName("null 入参口径：列表版 null→null、单条版 null→null（与 MapStruct 生成一致）")
    void null口径一致() {
        assertThat(WorkflowPoBaselineConverter.INSTANCE.toInstBackVOList(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toInstBackVOListFromDomain(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toInstBackVOFromDomain(null)).isNull();
        assertThat(WorkflowPoBaselineConverter.INSTANCE.toInstCCVOList(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toInstCCVOListFromDomain(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toInstCCVOFromDomain(null)).isNull();
    }
}
