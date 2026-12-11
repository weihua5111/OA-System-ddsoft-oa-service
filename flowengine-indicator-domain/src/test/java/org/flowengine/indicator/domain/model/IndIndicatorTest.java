package org.flowengine.indicator.domain.model;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 指标实体的领域规则测试。
 *
 * <p>缺省装配/补丁合并/启停取反原先散在 IndicatorWriteService 的
 * buildIndicator/applyPatch/toggleStatus 里，搬进实体后任何入口共用同一套口径。
 * 本测试锁住搬迁后的行为与搬迁前逐字一致（默认值对齐演示层 demoWriters）。
 */
@Tag("dev")
class IndIndicatorTest {

    private IndIndicatorDraft draft() {
        IndIndicatorDraft draft = new IndIndicatorDraft();
        draft.setCode("IND-001");
        draft.setName("售电量");
        draft.setUnit("亿千瓦时");
        draft.setKind("amount");
        return draft;
    }

    private IndIndicator created() {
        IndIndicator ind = new IndIndicator();
        ind.initForCreate(draft());
        return ind;
    }

    // ---------- initForCreate ----------

    @Test
    void 未填字段落新建缺省() {
        IndIndicator ind = created();
        assertEquals("月", ind.getCycle());
        assertEquals("人工填报", ind.getSource());
        assertEquals(1, ind.getDir());
        assertEquals(10, ind.getBase());
        assertEquals(100, ind.getTarget());
        assertEquals("售电量指标定义。", ind.getDefinition());
        assertEquals("按口径公式计算", ind.getFormula());
        assertEquals(2, ind.getPrecision());
        assertEquals(List.of("管制"), ind.getBoards());
        assertEquals("网/省/地", ind.getLevels());
        assertEquals("每月 5 日前", ind.getFirstOut());
        assertEquals("启用", ind.getStatus());
        assertEquals("未纳入监测", ind.getMonitorStatus());
        assertEquals("未接入", ind.getIngestStatus());
    }

    @Test
    void 显式传入的字段不被缺省覆盖() {
        IndIndicatorDraft draft = draft();
        draft.setCycle("周");
        draft.setSource("系统采集");
        draft.setDir(-1);
        draft.setBase(0.0);
        draft.setTarget(50.0);
        draft.setDefinition("自定义定义");
        draft.setFormula("a+b");
        draft.setPrecision(0);
        draft.setLevels("网/省");
        draft.setFirstOut("每周一");
        IndIndicator ind = new IndIndicator();
        ind.initForCreate(draft);
        assertEquals("周", ind.getCycle());
        assertEquals("系统采集", ind.getSource());
        assertEquals(-1, ind.getDir());
        assertEquals(0.0, ind.getBase());
        assertEquals(50.0, ind.getTarget());
        assertEquals("自定义定义", ind.getDefinition());
        assertEquals("a+b", ind.getFormula());
        assertEquals(0, ind.getPrecision());
        assertEquals("网/省", ind.getLevels());
        assertEquals("每周一", ind.getFirstOut());
    }

    @Test
    void 新建自带默认口径() {
        IndIndicator ind = created();
        assertEquals(1, ind.getCalibers().size());
        IndCaliber caliber = ind.getCalibers().get(0);
        assertEquals("默认口径", caliber.getName());
        assertTrue(caliber.isDefaultFlag());
        assertTrue(caliber.isEnabled());
        assertFalse(caliber.isIngested());
        assertEquals("新建默认口径", caliber.getNote());
    }

    @Test
    void 量指标技术属性缺省() {
        IndTech tech = created().getTech();
        assertEquals("PLT-IND-001", tech.getPlatformCode());
        assertEquals("量指标", tech.getAttr());
        assertEquals("绝对数", tech.getValueType());
        assertEquals("是", tech.getPersonal());
        assertEquals("(本年累计-去年同期累计)/去年同期累计×100%", tech.getYoyFormula());
        assertEquals("(本期-上期)/上期×100%", tech.getMomFormula());
        assertEquals("(实际值-目标值)/目标值×100%", tech.getDevFormula());
        assertEquals("月", tech.getMonitorCycle());
        assertEquals("月", tech.getMinCycle());
        assertEquals("待溯源", tech.getSrcSystem());
        assertEquals("亿千瓦时", tech.getSrcUnit());
        assertEquals("人工填报", tech.getSourceWay());
        assertEquals("T-1 月", tech.getRefreshRange());
        assertEquals("每月 5 日", tech.getDispatchFreq());
    }

    @Test
    void 率指标技术属性切率口径且监测周期跟随填报周期() {
        IndIndicatorDraft draft = draft();
        draft.setKind("rate");
        draft.setCycle("日");
        draft.setSrcSystem("采集系统");
        IndIndicator ind = new IndIndicator();
        ind.initForCreate(draft);
        assertEquals("率指标", ind.getTech().getAttr());
        assertEquals("相对数", ind.getTech().getValueType());
        assertEquals("日", ind.getTech().getMonitorCycle());
        assertEquals("日", ind.getTech().getMinCycle());
        assertEquals("采集系统", ind.getTech().getSrcSystem());
    }

    @Test
    void 新建不碰发号器由应用层给id() {
        IndIndicator ind = new IndIndicator();
        ind.setId("42");
        ind.initForCreate(draft());
        assertEquals("42", ind.getId());
    }

    // ---------- applyPatch ----------

    @Test
    void 空补丁不改任何字段() {
        IndIndicator ind = created();
        ind.applyPatch(new IndIndicatorPatch());
        assertEquals("IND-001", ind.getCode());
        assertEquals("售电量", ind.getName());
        assertEquals("亿千瓦时", ind.getUnit());
        assertEquals("amount", ind.getKind());
        assertEquals(1, ind.getDir());
        assertEquals(10, ind.getBase());
        assertEquals(100, ind.getTarget());
        assertEquals(2, ind.getPrecision());
        assertEquals("启用", ind.getStatus());
    }

    @Test
    void 非null字段覆盖且零值不视为未填() {
        IndIndicator ind = created();
        IndIndicatorPatch patch = new IndIndicatorPatch();
        patch.setName("新名称");
        patch.setDir(-1);
        patch.setBase(0.0);
        patch.setTarget(0.5);
        patch.setPrecision(0);
        patch.setStatus("停用");
        ind.applyPatch(patch);
        assertEquals("新名称", ind.getName());
        assertEquals(-1, ind.getDir());
        assertEquals(0.0, ind.getBase());
        assertEquals(0.5, ind.getTarget());
        assertEquals(0, ind.getPrecision());
        assertEquals("停用", ind.getStatus());
        assertEquals("IND-001", ind.getCode());
    }

    @Test
    void 补丁里的口径与关系不在此应用避免双写入口() {
        IndIndicator ind = created();
        List<IndCaliber> before = ind.getCalibers();
        IndIndicatorPatch patch = new IndIndicatorPatch();
        patch.setCalibers(List.of(new IndCaliber()));
        ind.applyPatch(patch);
        assertSame(before, ind.getCalibers());
        assertNull(ind.getRelations());
    }

    @Test
    void 补丁可整体替换技术属性与语义层() {
        IndIndicator ind = created();
        IndTech tech = new IndTech();
        IndSemantic semantics = new IndSemantic();
        IndIndicatorPatch patch = new IndIndicatorPatch();
        patch.setTech(tech);
        patch.setSemantics(semantics);
        patch.setOwnerBiz("张三");
        patch.setOwnerData("李四");
        patch.setLevel("一级");
        patch.setDataUpdatedAt("2026-12-12 10:00");
        ind.applyPatch(patch);
        assertSame(tech, ind.getTech());
        assertSame(semantics, ind.getSemantics());
        assertEquals("张三", ind.getOwnerBiz());
        assertEquals("李四", ind.getOwnerData());
        assertEquals("一级", ind.getLevel());
        assertEquals("2026-12-12 10:00", ind.getDataUpdatedAt());
    }

    // ---------- toggleStatus ----------

    @Test
    void 启用切停用再切回启用() {
        IndIndicator ind = created();
        assertEquals("停用", ind.toggleStatus());
        assertEquals("停用", ind.getStatus());
        assertEquals("启用", ind.toggleStatus());
        assertEquals("启用", ind.getStatus());
    }

    @Test
    void 非启用状态一律切回启用() {
        IndIndicator ind = created();
        ind.setStatus(null);
        assertEquals("启用", ind.toggleStatus());
        ind.setStatus("未知状态");
        assertEquals("启用", ind.toggleStatus());
        ind.setStatus("停用");
        assertEquals("启用", ind.toggleStatus());
    }
}