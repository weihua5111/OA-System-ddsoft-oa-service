package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;
import org.flowengine.okr.domain.enums.KrTypeEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 关键结果实体的领域规则测试。
 *
 * <p>这些规则原先散在 KeyResultApplicationService 的 create/update/calcAndFillProgress 里，
 * 回写三值还与 CheckinApplicationService.backfillKeyResult 各写一遍。搬进实体后，
 * 任何入口改这个实体都过同一套校验。本测试锁住搬迁后的行为与搬迁前逐字一致——
 * 包括异常文案，因为前端可能按文案提示，改字等于改对外表现。
 */
@Tag("dev")
class FeOkrKeyResultTest {

    private FeOkrKeyResult kr() {
        return new FeOkrKeyResult()
                .setTitle("营收增长")
                .setOwnerId(1001L)
                .setObjectiveId(10L)
                .setMetricType(KrMetricTypeEnum.NUMERIC.getCode())
                .setDirection(KrDirectionEnum.INCREASE.getCode())
                .setStartValue(BigDecimal.ZERO)
                .setTargetValue(new BigDecimal("100"));
    }

    // ---------- requireIdentity ----------

    @Test
    void 标题与负责人齐备时通过() {
        assertDoesNotThrow(() -> kr().requireIdentity());
    }

    @Test
    void 标题为空或空白均拒绝且文案一致() {
        for (String bad : new String[]{null, "", "   "}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> kr().setTitle(bad).requireIdentity());
            assertEquals("关键结果标题不能为空", ex.getMessage());
        }
    }

    @Test
    void 负责人为空拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> kr().setOwnerId(null).requireIdentity());
        assertEquals("关键结果负责人不能为空", ex.getMessage());
    }

    // ---------- validateMetricAndValues ----------

    @Test
    void 数值型三值齐备且方向自洽时通过() {
        assertDoesNotThrow(() -> kr().validateMetricAndValues());
    }

    @Test
    void 非法指标类型拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> kr().setMetricType("ratio").validateMetricAndValues());
        assertEquals("非法指标类型：ratio", ex.getMessage());
    }

    @Test
    void 指标类型为空按数值型校验() {
        // ofCode 对空值回落 NUMERIC，缺基线必须被拦下，不能因为没填类型就跳过数值校验
        ServiceException ex = assertThrows(ServiceException.class,
                () -> kr().setMetricType(null).setStartValue(null).validateMetricAndValues());
        assertEquals("关键结果必须填写基线值", ex.getMessage());
    }

    @Test
    void 里程碑与布尔型跳过数值校验() {
        assertDoesNotThrow(() -> kr().setMetricType(KrMetricTypeEnum.MILESTONE.getCode())
                .setStartValue(null).setTargetValue(null).validateMetricAndValues());
        assertDoesNotThrow(() -> kr().setMetricType(KrMetricTypeEnum.BOOLEAN.getCode())
                .setStartValue(null).setTargetValue(null).validateMetricAndValues());
    }

    @Test
    void 缺基线或缺目标值拒绝() {
        assertEquals("关键结果必须填写基线值",
                assertThrows(ServiceException.class,
                        () -> kr().setStartValue(null).validateMetricAndValues()).getMessage());
        assertEquals("关键结果必须填写目标值",
                assertThrows(ServiceException.class,
                        () -> kr().setTargetValue(null).validateMetricAndValues()).getMessage());
    }

    @Test
    void 基线等于目标拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> kr().setTargetValue(BigDecimal.ZERO).validateMetricAndValues());
        assertEquals("基线值与目标值不能相同，否则无法计算评分", ex.getMessage());
    }

    @Test
    void 逆向指标目标值大于基线拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> kr().setDirection(KrDirectionEnum.DECREASE.getCode())
                        .setStartValue(new BigDecimal("20")).setTargetValue(new BigDecimal("100"))
                        .validateMetricAndValues());
        assertEquals("逆向指标的目标值应小于基线值，请检查方向或数值", ex.getMessage());
    }

    @Test
    void 正向指标目标值小于基线拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> kr().setStartValue(new BigDecimal("100")).setTargetValue(new BigDecimal("20"))
                        .validateMetricAndValues());
        assertEquals("正向指标的目标值应大于基线值，请检查方向或数值", ex.getMessage());
    }

    @Test
    void 逆向指标基线高于目标时通过() {
        assertDoesNotThrow(() -> kr().setDirection(KrDirectionEnum.DECREASE.getCode())
                .setStartValue(new BigDecimal("100")).setTargetValue(new BigDecimal("20"))
                .validateMetricAndValues());
    }

    @Test
    void 保持型不做方向与数值大小校验() {
        assertDoesNotThrow(() -> kr().setDirection(KrDirectionEnum.MAINTAIN.getCode())
                .setStartValue(new BigDecimal("100")).setTargetValue(new BigDecimal("20"))
                .validateMetricAndValues());
    }

    // ---------- inheritFrom ----------

    @Test
    void 周期一律随目标而部门只在未指定时回退() {
        FeOkrObjective objective = new FeOkrObjective().setId(10L).setCycleId(88L).setDeptId(5L);
        FeOkrKeyResult k = kr().setCycleId(999L).setDeptId(null);
        k.inheritFrom(objective);
        assertEquals(88L, k.getCycleId(), "周期必须随目标，调用方传入的其它周期要被覆盖");
        assertEquals(5L, k.getDeptId(), "部门未指定时回退到目标部门");

        FeOkrKeyResult explicit = kr().setDeptId(7L);
        explicit.inheritFrom(objective);
        assertEquals(7L, explicit.getDeptId(), "显式指定的部门不被覆盖");
    }

    // ---------- initForCreate ----------

    @Test
    void 创建缺省值只补空不覆盖显式值() {
        FeOkrKeyResult k = kr().setKrType(null).setDirection(null).setStatus(null);
        k.initForCreate();
        assertEquals(KrTypeEnum.COMMITTED.getCode(), k.getKrType());
        assertEquals(KrDirectionEnum.INCREASE.getCode(), k.getDirection());
        assertEquals("active", k.getStatus());
        assertEquals("0", k.getDelFlag());

        FeOkrKeyResult explicit = kr()
                .setKrType(KrTypeEnum.ASPIRATIONAL.getCode())
                .setDirection(KrDirectionEnum.DECREASE.getCode())
                .setStatus("closed");
        explicit.initForCreate();
        assertEquals(KrTypeEnum.ASPIRATIONAL.getCode(), explicit.getKrType());
        assertEquals(KrDirectionEnum.DECREASE.getCode(), explicit.getDirection());
        assertEquals("closed", explicit.getStatus());
    }

    @Test
    void 创建时进度由三值推算且忽略外部传入() {
        FeOkrKeyResult k = kr().setProgress(99).setCurrentValue(new BigDecimal("50"));
        k.initForCreate();
        assertEquals(50, k.getProgress(), "外部传入的 progress 必须被三值推算覆盖（核心红线）");
    }

    // ---------- recomputeProgress / applyReading ----------

    @Test
    void 进度按三值推算() {
        FeOkrKeyResult k = kr().setCurrentValue(new BigDecimal("50"));
        k.recomputeProgress();
        assertEquals(50, k.getProgress());
    }

    @Test
    void 落读数时当前值进度建议分一起写() {
        FeOkrKeyResult k = kr();
        k.applyReading(new BigDecimal("50"));
        assertEquals(new BigDecimal("50"), k.getCurrentValue());
        assertEquals(50, k.getProgress());
        assertEquals(new BigDecimal("0.5000"), k.getScore(), "建议分派生自三值，必须同步刷新");
    }

    @Test
    void 逆向指标落读数按反向公式推算() {
        FeOkrKeyResult k = kr().setDirection(KrDirectionEnum.DECREASE.getCode())
                .setStartValue(new BigDecimal("100")).setTargetValue(new BigDecimal("20"));
        k.applyReading(new BigDecimal("60"));
        // (100-60)/(100-20) = 0.5
        assertEquals(50, k.getProgress());
        assertEquals(new BigDecimal("0.5000"), k.getScore());
    }

    @Test
    void 三值缺失时进度折算为0且建议分为空() {
        FeOkrKeyResult k = kr().setStartValue(null).setTargetValue(null);
        k.applyReading(new BigDecimal("50"));
        assertEquals(0, k.getProgress(), "ProgressCalculator 永不抛异常，非法输入折算 0");
        assertNull(k.getScore(), "缺基线时不可评分，null 区分「没做到」与「没填基线」");
    }

    // ---------- requireMetricValue ----------

    @Test
    void 数值型打卡缺指标值拒绝且文案一致() {
        assertEquals("数值型关键结果必须填写本次指标值",
                assertThrows(ServiceException.class, () -> kr().requireMetricValue(null)).getMessage());
        assertDoesNotThrow(() -> kr().requireMetricValue(BigDecimal.ZERO));
    }

    @Test
    void 里程碑与布尔型打卡不要求指标值() {
        assertDoesNotThrow(() -> kr().setMetricType(KrMetricTypeEnum.MILESTONE.getCode())
                .requireMetricValue(null));
        assertDoesNotThrow(() -> kr().setMetricType(KrMetricTypeEnum.BOOLEAN.getCode())
                .requireMetricValue(null));
    }

    // ---------- applyUpdateFrom ----------

    @Test
    void 编辑只覆盖允许字段并重算进度() {
        FeOkrKeyResult exist = kr().setCurrentValue(new BigDecimal("50")).setProgress(50)
                .setScore(new BigDecimal("0.5000")).setAttachJson("[{\"name\":\"旧附件\"}]");
        FeOkrKeyResult patch = kr().setTitle("新标题").setDescription("新描述")
                .setTargetValue(new BigDecimal("200")).setUnit("万元")
                .setWeight(new BigDecimal("30")).setSortOrder(2);
        exist.applyUpdateFrom(patch);
        assertEquals("新标题", exist.getTitle());
        assertEquals("新描述", exist.getDescription());
        assertEquals(new BigDecimal("200"), exist.getTargetValue());
        assertEquals("万元", exist.getUnit());
        assertEquals(new BigDecimal("30"), exist.getWeight());
        assertEquals(2, exist.getSortOrder());
        assertEquals(25, exist.getProgress(), "目标值变了进度随之重算：50/200");
        assertEquals(new BigDecimal("50"), exist.getCurrentValue(), "currentValue 是打卡的事实记录，编辑不得改");
        assertEquals(new BigDecimal("0.5000"), exist.getScore(), "score 只能由打卡链路刷新，编辑不得改");
    }

    @Test
    void 附件不传即不改传空串则清空() {
        FeOkrKeyResult exist = kr().setAttachJson("[{\"name\":\"旧附件\"}]");
        exist.applyUpdateFrom(kr().setAttachJson(null));
        assertEquals("[{\"name\":\"旧附件\"}]", exist.getAttachJson(), "不传附件不得清掉别人刚上传的附件");

        exist.applyUpdateFrom(kr().setAttachJson(""));
        assertEquals("", exist.getAttachJson(), "显式传空串是清空附件的合法操作");
    }
}