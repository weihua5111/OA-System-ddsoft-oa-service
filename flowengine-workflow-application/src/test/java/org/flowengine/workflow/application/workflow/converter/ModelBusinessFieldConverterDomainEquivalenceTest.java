package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.dto.ModelCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ModelUpdateDTO;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 业务表单字段 领域目标版本与 PO 目标版本的 MapStruct 映射等价核验
 * （AD-002 第八批，ModelApplicationService 注入端口化）。
 *
 * <p>同一字段清单（ModelBusinessFields 21 字段）、同一 null 策略
 * （create=IGNORE 不覆盖已设值，update=SET_TO_NULL 清空生效），
 * 两个目标类型的生成赋值必须逐字段等价；非业务字段（modelKey/status/version/
 * modelEditorJson/formJson/formType）两侧都不得被触碰。
 */
@DisplayName("ModelBusinessFieldConverter 域目标映射等价（第八批）")
@Tag("dev")
class ModelBusinessFieldConverterDomainEquivalenceTest {

    private static ModelCreateDTO fullCreateDto() {
        ModelCreateDTO dto = new ModelCreateDTO();
        dto.setModelName("请假流程");
        dto.setCategoryId(9L);
        dto.setDescription("描述");
        dto.setIntroduce("简介");
        dto.setCover("cover.png");
        dto.setPreview("preview.png");
        dto.setCreateImage("icon.png");
        dto.setPricing(new BigDecimal("12.50"));
        dto.setPricingTime("1");
        dto.setCanTry(7);
        dto.setExternalUse(1);
        dto.setMarketGroup("办公");
        dto.setIndustry("制造");
        dto.setType("审批");
        dto.setShelvesMarket("1");
        dto.setRecommend("1");
        dto.setBoutique("0");
        dto.setSelectedMark("1");
        dto.setUseMost("0");
        dto.setJustIn("1");
        dto.setDept("100,200");
        return dto;
    }

    /** 21 个业务字段逐一差分（PO 版 vs 领域版），并返回非业务字段是否被触碰的断言基础。 */
    private static void assertBusinessFieldsEqual(WorkflowModelPO po, WorkflowModel m) {
        assertThat(m.getModelName()).isEqualTo(po.getModelName());
        assertThat(m.getCategoryId()).isEqualTo(po.getCategoryId());
        assertThat(m.getDescription()).isEqualTo(po.getDescription());
        assertThat(m.getIntroduce()).isEqualTo(po.getIntroduce());
        assertThat(m.getCover()).isEqualTo(po.getCover());
        assertThat(m.getPreview()).isEqualTo(po.getPreview());
        assertThat(m.getCreateImage()).isEqualTo(po.getCreateImage());
        assertThat(m.getPricing()).isEqualTo(po.getPricing());
        assertThat(m.getPricingTime()).isEqualTo(po.getPricingTime());
        assertThat(m.getCanTry()).isEqualTo(po.getCanTry());
        assertThat(m.getExternalUse()).isEqualTo(po.getExternalUse());
        assertThat(m.getMarketGroup()).isEqualTo(po.getMarketGroup());
        assertThat(m.getIndustry()).isEqualTo(po.getIndustry());
        assertThat(m.getType()).isEqualTo(po.getType());
        assertThat(m.getShelvesMarket()).isEqualTo(po.getShelvesMarket());
        assertThat(m.getRecommend()).isEqualTo(po.getRecommend());
        assertThat(m.getBoutique()).isEqualTo(po.getBoutique());
        assertThat(m.getSelectedMark()).isEqualTo(po.getSelectedMark());
        assertThat(m.getUseMost()).isEqualTo(po.getUseMost());
        assertThat(m.getJustIn()).isEqualTo(po.getJustIn());
        assertThat(m.getDept()).isEqualTo(po.getDept());
    }

    private static WorkflowModelPO presetPo() {
        WorkflowModelPO po = new WorkflowModelPO();
        po.setModelKey("keepKey");
        po.setStatus("draft");
        po.setVersion(1);
        po.setDelFlag(0);
        po.setLatestVersion(true);
        po.setModelEditorJson("<xml/>");
        po.setFormJson("{}");
        po.setFormType("design");
        return po;
    }

    private static WorkflowModel presetDomain() {
        WorkflowModel m = new WorkflowModel();
        m.setModelKey("keepKey");
        m.setStatus("draft");
        m.setVersion(1);
        m.setDelFlag(0);
        m.setLatestVersion(true);
        m.setModelEditorJson("<xml/>");
        m.setFormJson("{}");
        m.setFormType("design");
        return m;
    }

    private static void assertNonBusinessUntouched(WorkflowModelPO po, WorkflowModel m) {
        assertThat(po.getModelKey()).isEqualTo("keepKey");
        assertThat(m.getModelKey()).isEqualTo("keepKey");
        assertThat(po.getStatus()).isEqualTo("draft");
        assertThat(m.getStatus()).isEqualTo("draft");
        assertThat(po.getVersion()).isEqualTo(1);
        assertThat(m.getVersion()).isEqualTo(1);
        assertThat(po.getModelEditorJson()).isEqualTo("<xml/>");
        assertThat(m.getModelEditorJson()).isEqualTo("<xml/>");
        assertThat(po.getFormJson()).isEqualTo("{}");
        assertThat(m.getFormJson()).isEqualTo("{}");
        assertThat(po.getFormType()).isEqualTo("design");
        assertThat(m.getFormType()).isEqualTo("design");
    }

    @Test
    @DisplayName("创建全量: 21 业务字段两侧逐一相等，非业务字段两侧不被触碰")
    void 创建全量字段差分() {
        ModelCreateDTO dto = fullCreateDto();
        WorkflowModelPO po = presetPo();
        WorkflowModel m = presetDomain();

        WorkflowModelPO retPo = ModelBusinessFieldPoBaselineConverter.INSTANCE.applyCreateFields(dto, po);
        WorkflowModel retM = ModelBusinessFieldConverter.INSTANCE.applyCreateFieldsToDomain(dto, m);

        assertThat(retPo).isSameAs(po);
        assertThat(retM).isSameAs(m);
        assertBusinessFieldsEqual(po, m);
        assertNonBusinessUntouched(po, m);
        assertThat(m.getModelName()).isEqualTo("请假流程");
        assertThat(m.getPricing()).isEqualByComparingTo("12.50");
    }

    @Test
    @DisplayName("创建空源: IGNORE 策略两侧都不覆盖已设值（modelKey 等先行设置不被冲掉）")
    void 创建空源不覆盖() {
        ModelCreateDTO dto = new ModelCreateDTO();
        WorkflowModelPO po = presetPo();
        po.setModelName("旧名");
        po.setPricing(new BigDecimal("9.90"));
        WorkflowModel m = presetDomain();
        m.setModelName("旧名");
        m.setPricing(new BigDecimal("9.90"));

        ModelBusinessFieldPoBaselineConverter.INSTANCE.applyCreateFields(dto, po);
        ModelBusinessFieldConverter.INSTANCE.applyCreateFieldsToDomain(dto, m);

        assertBusinessFieldsEqual(po, m);
        assertThat(m.getModelName()).isEqualTo("旧名");
        assertThat(m.getPricing()).isEqualByComparingTo("9.90");
        assertNonBusinessUntouched(po, m);
    }

    @Test
    @DisplayName("更新全量提交: SET_TO_NULL 两侧同清空（pricing/canTry/categoryId 传 null 必须落 null）")
    void 更新清空生效() {
        ModelUpdateDTO dto = new ModelUpdateDTO();
        dto.setModelName("新名");
        // pricing/canTry/categoryId 等其余业务字段不传 → null 也必须写入
        WorkflowModelPO po = presetPo();
        po.setModelName("旧名");
        po.setPricing(new BigDecimal("12.50"));
        po.setCanTry(7);
        po.setCategoryId(9L);
        WorkflowModel m = presetDomain();
        m.setModelName("旧名");
        m.setPricing(new BigDecimal("12.50"));
        m.setCanTry(7);
        m.setCategoryId(9L);

        ModelBusinessFieldPoBaselineConverter.INSTANCE.applyUpdateFields(dto, po);
        ModelBusinessFieldConverter.INSTANCE.applyUpdateFieldsToDomain(dto, m);

        assertBusinessFieldsEqual(po, m);
        assertThat(m.getModelName()).isEqualTo("新名");
        assertThat(m.getPricing()).isNull();
        assertThat(m.getCanTry()).isNull();
        assertThat(m.getCategoryId()).isNull();
        assertNonBusinessUntouched(po, m);
    }

    @Test
    @DisplayName("更新空源: 21 业务字段两侧全部置 null，非业务字段仍不被触碰")
    void 更新空源全清空() {
        ModelUpdateDTO dto = new ModelUpdateDTO();
        WorkflowModelPO po = presetPo();
        po.setModelName("旧名");
        po.setDept("100");
        WorkflowModel m = presetDomain();
        m.setModelName("旧名");
        m.setDept("100");

        ModelBusinessFieldPoBaselineConverter.INSTANCE.applyUpdateFields(dto, po);
        ModelBusinessFieldConverter.INSTANCE.applyUpdateFieldsToDomain(dto, m);

        assertBusinessFieldsEqual(po, m);
        assertThat(m.getModelName()).isNull();
        assertThat(m.getDept()).isNull();
        assertNonBusinessUntouched(po, m);
    }
}