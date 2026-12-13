package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * InstInfoPO→VO（MapStruct 生成）与 InstInfo→VO（手写 Full 版）字段集差分锁定
 * （AD-002 第十一批收藏服务端口化先行）。
 *
 * <p>收藏列表端口化后由 {@code toInstInfoVO(InstInfoPO)} 换用
 * {@code toInstInfoVOFromInstInfoFull(InstInfo)}，两条映射必须逐字段等价（差分=0，含 updateTime），
 * 否则前端收藏列表会静默丢字段。本测试用同一组字段值分别构造 PO 与领域模型，
 * 反射遍历 {@link InstInfoVO} 全部声明字段逐一比对，任何一侧漏映射/错映射即红。
 * 同时钉死 userId/userName/deptName/curhandler 四个被 ignore 的字段两侧均为 null。
 */
@DisplayName("InstInfoVO 两条映射字段集差分=0")
@Tag("dev")
class InstInfoVoFullMappingEquivalenceTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 11, 30, 0);

    private static InstInfoPO fullPo() {
        InstInfoPO po = new InstInfoPO();
        po.setId(9L);
        po.setInstId("inst-001");
        po.setName("请假申请");
        po.setProcessName("请假流程");
        po.setSn("SN-001");
        po.setStartime(T1);
        po.setStarter("1001");
        po.setStarterName("张三");
        po.setUrgency("urgent");
        po.setUrgencyName("紧急");
        po.setNum("N-1");
        po.setWorkNameExpression("expr");
        po.setStepFormInfo("{}");
        po.setStatus(1);
        po.setHoldUpStatus(0);
        po.setTimeOutStatus(0);
        po.setDeleteStatus(0);
        po.setExcelTotalAddress("total.xlsx");
        po.setExcelMonthAddress("month.xlsx");
        po.setProcId("pid-1");
        po.setProcKey("pkey");
        po.setModelid("m-1");
        po.setCurrentStepId("s-1");
        po.setCurrentStepName("部门审批");
        po.setTaskid("task-1");
        po.setStepid("step-1");
        po.setBusinessKey("bk-1");
        po.setBusinessType("bt-1");
        po.setFormId("f-1");
        po.setFrmVer("2");
        po.setTenantId(100L);
        po.setCreateTime(T1);
        po.setUpdateTime(T2);
        po.setDelFlag(0);
        return po;
    }

    private static InstInfo fullDomain() {
        return InstInfo.builder()
                .id(9L)
                .instId("inst-001")
                .name("请假申请")
                .processName("请假流程")
                .sn("SN-001")
                .startime(T1)
                .starter("1001")
                .urgency("urgent")
                .urgencyName("紧急")
                .num("N-1")
                .workNameExpression("expr")
                .stepFormInfo("{}")
                .status(1)
                .holdUpStatus(0)
                .timeOutStatus(0)
                .deleteStatus(0)
                .excelTotalAddress("total.xlsx")
                .excelMonthAddress("month.xlsx")
                .procId("pid-1")
                .procKey("pkey")
                .modelid("m-1")
                .currentStepId("s-1")
                .currentStepName("部门审批")
                .taskid("task-1")
                .stepid("step-1")
                .businessKey("bk-1")
                .businessType("bt-1")
                .formId("f-1")
                .frmVer("2")
                .tenantId(100L)
                .createTime(T1)
                .updateTime(T2)
                .delFlag(0)
                .build();
    }

    @Test
    @DisplayName("全字段赋值：PO→VO 与 InstInfo→VO 逐字段相等（含 updateTime），差分=0")
    void 全字段映射差分应为零() throws Exception {
        InstInfoVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toInstInfoVO(fullPo());
        InstInfoVO fromDomain = WorkflowPOConverter.INSTANCE.toInstInfoVOFromInstInfoFull(fullDomain());

        assertThat(fromPo).isNotNull();
        assertThat(fromDomain).isNotNull();
        for (Field field : InstInfoVO.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                continue;
            }
            field.setAccessible(true);
            assertThat(field.get(fromDomain))
                    .as("字段 %s 两条映射必须一致", field.getName())
                    .isEqualTo(field.get(fromPo));
        }
    }

    @Test
    @DisplayName("ignore 的四字段两侧均保持 null：userId/userName/deptName/curhandler")
    void 忽略字段两侧均为null() {
        InstInfoVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toInstInfoVO(fullPo());
        InstInfoVO fromDomain = WorkflowPOConverter.INSTANCE.toInstInfoVOFromInstInfoFull(fullDomain());

        assertThat(fromPo.getUserId()).isNull();
        assertThat(fromPo.getUserName()).isNull();
        assertThat(fromPo.getDeptName()).isNull();
        assertThat(fromPo.getCurhandler()).isNull();
        assertThat(fromDomain.getUserId()).isNull();
        assertThat(fromDomain.getUserName()).isNull();
        assertThat(fromDomain.getDeptName()).isNull();
        assertThat(fromDomain.getCurhandler()).isNull();
    }

    @Test
    @DisplayName("null 入参：两条映射均返回 null")
    void null入参两侧均返回null() {
        assertThat(WorkflowPoBaselineConverter.INSTANCE.toInstInfoVO(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toInstInfoVOFromInstInfoFull(null)).isNull();
    }

    @Test
    @DisplayName("全 null 字段：两条映射输出仍逐字段相等（null 语义一致）")
    void 全null字段映射差分应为零() throws Exception {
        InstInfoVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toInstInfoVO(new InstInfoPO());
        InstInfoVO fromDomain = WorkflowPOConverter.INSTANCE.toInstInfoVOFromInstInfoFull(new InstInfo());

        for (Field field : InstInfoVO.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                continue;
            }
            field.setAccessible(true);
            assertThat(field.get(fromDomain))
                    .as("字段 %s 两条映射必须一致", field.getName())
                    .isEqualTo(field.get(fromPo));
        }
    }
}