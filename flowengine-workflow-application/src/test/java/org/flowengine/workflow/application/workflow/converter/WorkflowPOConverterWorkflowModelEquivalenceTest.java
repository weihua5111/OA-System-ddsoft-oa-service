package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.vo.WorkflowModelVO;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 流程模型 领域模型→VO 与 MapStruct 生成 PO→VO 的映射等价核验
 * （AD-002 第八批，ModelApplicationService 注入端口化）。
 *
 * <p>逐字段差分：同一组值分别走 {@code toWorkflowModelVO(WorkflowModelPO)}（生成代码）
 * 与 {@code toWorkflowModelVOFromDomain(WorkflowModel)}（生成代码，ignore/显式清单逐字一致），
 * VO 全部 35 个字段必须逐一相等——setter 集不得多映射也不得漏映射
 * （modelId/modelType/modelContent/diagramData/deptName/catename/creatorName/creatime 两侧恒 null；
 * id 两侧同走 String.valueOf，null id 同得 "null" 字面量；createBy 两侧同走 parseSaTokenUserId）。
 */
@DisplayName("WorkflowPOConverter 流程模型域映射等价（第八批）")
@Tag("dev")
class WorkflowPOConverterWorkflowModelEquivalenceTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 11, 30);

    private static WorkflowModelPO fullPo() {
        WorkflowModelPO po = new WorkflowModelPO();
        po.setId(9007199254740993L);
        po.setModelKey("leaveProcess");
        po.setModelName("请假流程");
        po.setVersion(3);
        po.setCategoryId(9L);
        po.setDescription("描述");
        po.setStatus("published");
        po.setDelFlag(0);
        po.setCreateBy("sys_user:1001");
        po.setCreateTime(T1);
        po.setUpdateTime(T2);
        po.setIntroduce("简介");
        po.setCover("cover.png");
        po.setPreview("preview.png");
        po.setCreateImage("icon.png");
        po.setPricing(new BigDecimal("12.50"));
        po.setPricingTime("1");
        po.setCanTry(7);
        po.setExternalUse(1);
        po.setMarketGroup("办公");
        po.setIndustry("制造");
        po.setType("审批");
        po.setShelvesMarket("1");
        po.setRecommend("1");
        po.setBoutique("0");
        po.setSelectedMark("1");
        po.setUseMost("0");
        po.setJustIn("1");
        po.setDept("100,200");
        return po;
    }

    private static WorkflowModel fullDomain() {
        WorkflowModel m = new WorkflowModel();
        m.setId(9007199254740993L);
        m.setModelKey("leaveProcess");
        m.setModelName("请假流程");
        m.setVersion(3);
        m.setCategoryId(9L);
        m.setDescription("描述");
        m.setStatus("published");
        m.setDelFlag(0);
        m.setCreateBy("sys_user:1001");
        m.setCreateTime(T1);
        m.setUpdateTime(T2);
        m.setIntroduce("简介");
        m.setCover("cover.png");
        m.setPreview("preview.png");
        m.setCreateImage("icon.png");
        m.setPricing(new BigDecimal("12.50"));
        m.setPricingTime("1");
        m.setCanTry(7);
        m.setExternalUse(1);
        m.setMarketGroup("办公");
        m.setIndustry("制造");
        m.setType("审批");
        m.setShelvesMarket("1");
        m.setRecommend("1");
        m.setBoutique("0");
        m.setSelectedMark("1");
        m.setUseMost("0");
        m.setJustIn("1");
        m.setDept("100,200");
        return m;
    }

    @Test
    @DisplayName("全字段差分: 35 个 VO 字段逐一相等（含 ignore 清单两侧恒 null）")
    void 全字段差分为零() {
        WorkflowModelVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toWorkflowModelVO(fullPo());
        WorkflowModelVO fromDomain = WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(fullDomain());

        assertThat(fromDomain).usingRecursiveComparison().isEqualTo(fromPo);
        assertThat(fromPo.getId()).isEqualTo("9007199254740993");
        assertThat(fromPo.getName()).isEqualTo("请假流程");
        assertThat(fromPo.getCategory()).isEqualTo("9");
        assertThat(fromPo.getCreateBy()).isEqualTo(1001L);
        assertThat(fromPo.getModelId()).isNull();
        assertThat(fromPo.getModelType()).isNull();
        assertThat(fromPo.getModelContent()).isNull();
        assertThat(fromPo.getDiagramData()).isNull();
        assertThat(fromPo.getDeptName()).isNull();
        assertThat(fromPo.getCatename()).isNull();
        assertThat(fromPo.getCreatorName()).isNull();
        assertThat(fromPo.getCreatime()).isNull();
    }

    @Test
    @DisplayName("null id: 两侧同走 String.valueOf 得 \"null\" 字面量，不得改成 null 安全")
    void nullId两侧同字面量() {
        WorkflowModelPO po = new WorkflowModelPO();
        WorkflowModel m = new WorkflowModel();

        WorkflowModelVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toWorkflowModelVO(po);
        WorkflowModelVO fromDomain = WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(m);

        assertThat(fromPo.getId()).isEqualTo("null");
        assertThat(fromDomain.getId()).isEqualTo("null");
        assertThat(fromDomain).usingRecursiveComparison().isEqualTo(fromPo);
    }

    @Test
    @DisplayName("createBy 解析: SaToken/纯数字/脏数据三态两侧同收敛")
    void createBy三态同收敛() {
        for (String raw : new String[] {"sys_user:1001", "1001", "abc", null, " "}) {
            WorkflowModelPO po = new WorkflowModelPO();
            po.setCreateBy(raw);
            WorkflowModel m = new WorkflowModel();
            m.setCreateBy(raw);

            WorkflowModelVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toWorkflowModelVO(po);
            WorkflowModelVO fromDomain = WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(m);
            assertThat(fromDomain.getCreateBy()).isEqualTo(fromPo.getCreateBy());
        }
    }

    @Test
    @DisplayName("列表映射: null 入参返回 null、空列表返回空、逐元素与 PO 版等价")
    void 列表映射口径() {
        assertThat(WorkflowPOConverter.INSTANCE.toWorkflowModelVOListFromDomain(null)).isNull();
        assertThat(WorkflowPOConverter.INSTANCE.toWorkflowModelVOListFromDomain(List.of())).isEmpty();

        List<WorkflowModelVO> fromPo = WorkflowPoBaselineConverter.INSTANCE.toWorkflowModelVOList(List.of(fullPo()));
        List<WorkflowModelVO> fromDomain =
                WorkflowPOConverter.INSTANCE.toWorkflowModelVOListFromDomain(List.of(fullDomain()));
        assertThat(fromDomain).usingRecursiveComparison().isEqualTo(fromPo);
    }

    @Test
    @DisplayName("部分列查询: selectAllModels 未选列两侧同为 null（updateTime 等不得漂移）")
    void 部分列查询null等价() {
        WorkflowModelPO po = new WorkflowModelPO();
        po.setId(5L);
        po.setModelKey("k");
        po.setStatus("draft");
        WorkflowModel m = new WorkflowModel();
        m.setId(5L);
        m.setModelKey("k");
        m.setStatus("draft");

        WorkflowModelVO fromPo = WorkflowPoBaselineConverter.INSTANCE.toWorkflowModelVO(po);
        WorkflowModelVO fromDomain = WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(m);

        assertThat(fromDomain).usingRecursiveComparison().isEqualTo(fromPo);
        assertThat(fromPo.getUpdateTime()).isNull();
        assertThat(fromDomain.getUpdateTime()).isNull();
    }
}