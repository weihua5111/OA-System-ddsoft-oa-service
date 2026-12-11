package org.flowengine.indicator.domain.model;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 口径实体的领域规则测试。
 *
 * <p>同名合并（mergeCaliber）与新增缺省原先写在 IndicatorWriteService.saveCaliber 里，
 * 搬进实体后锁住「null＝保持原值、显式 false 也要覆盖」的补丁语义与新增口径的强制缺省。
 */
@Tag("dev")
class IndCaliberTest {

    private IndCaliber caliber() {
        IndCaliber caliber = new IndCaliber();
        caliber.setName("默认口径");
        caliber.setDefaultFlag(true);
        caliber.setEnabled(true);
        caliber.setIngested(true);
        caliber.setNote("原备注");
        caliber.setVersion("v1.3");
        caliber.setEffectiveFrom("2026-01-01");
        caliber.setEffectiveTo("2026-12-31");
        caliber.setOwner("张三");
        caliber.setAdditive("additive");
        return caliber;
    }

    // ---------- mergeFrom ----------

    @Test
    void 空补丁保持全部原值() {
        IndCaliber caliber = caliber();
        caliber.mergeFrom(new IndCaliberPayload());
        assertTrue(caliber.isDefaultFlag());
        assertTrue(caliber.isEnabled());
        assertTrue(caliber.isIngested());
        assertEquals("原备注", caliber.getNote());
        assertEquals("v1.3", caliber.getVersion());
        assertEquals("2026-01-01", caliber.getEffectiveFrom());
        assertEquals("2026-12-31", caliber.getEffectiveTo());
        assertEquals("张三", caliber.getOwner());
        assertEquals("additive", caliber.getAdditive());
    }

    @Test
    void 显式false覆盖布尔原值不与未传混淆() {
        IndCaliber caliber = caliber();
        IndCaliberPayload payload = new IndCaliberPayload();
        payload.setDefaultFlag(false);
        payload.setEnabled(false);
        payload.setIngested(false);
        caliber.mergeFrom(payload);
        assertFalse(caliber.isDefaultFlag());
        assertFalse(caliber.isEnabled());
        assertFalse(caliber.isIngested());
    }

    @Test
    void 非null字段逐一覆盖() {
        IndCaliber caliber = caliber();
        IndCaliberPayload payload = new IndCaliberPayload();
        payload.setNote("新备注");
        payload.setVersion("v2.0");
        payload.setEffectiveFrom("2027-01-01");
        payload.setEffectiveTo("");
        payload.setOwner("李四");
        payload.setAdditive("semi");
        caliber.mergeFrom(payload);
        assertEquals("新备注", caliber.getNote());
        assertEquals("v2.0", caliber.getVersion());
        assertEquals("2027-01-01", caliber.getEffectiveFrom());
        assertEquals("", caliber.getEffectiveTo());
        assertEquals("李四", caliber.getOwner());
        assertEquals("semi", caliber.getAdditive());
        assertEquals("默认口径", caliber.getName());
    }

    @Test
    void 合并不改名() {
        IndCaliber caliber = caliber();
        IndCaliberPayload payload = new IndCaliberPayload();
        payload.setName("别的口径");
        caliber.mergeFrom(payload);
        assertEquals("默认口径", caliber.getName());
    }

    // ---------- initAsNew ----------

    @Test
    void 新增口径强制非默认启用未接入() {
        IndCaliberPayload payload = new IndCaliberPayload();
        payload.setName("新口径");
        payload.setDefaultFlag(true);
        payload.setEnabled(false);
        payload.setIngested(true);
        IndCaliber caliber = new IndCaliber();
        caliber.initAsNew(payload);
        assertEquals("新口径", caliber.getName());
        assertFalse(caliber.isDefaultFlag());
        assertTrue(caliber.isEnabled());
        assertFalse(caliber.isIngested());
    }

    @Test
    void 新增口径备注未填落空串其余照抄() {
        IndCaliberPayload payload = new IndCaliberPayload();
        payload.setName("新口径");
        payload.setVersion("v9.9");
        payload.setEffectiveFrom("2026-06-01");
        payload.setEffectiveTo("2026-06-30");
        payload.setOwner("王五");
        payload.setAdditive("non-additive");
        IndCaliber caliber = new IndCaliber();
        caliber.initAsNew(payload);
        assertEquals("", caliber.getNote());
        assertEquals("v9.9", caliber.getVersion());
        assertEquals("2026-06-01", caliber.getEffectiveFrom());
        assertEquals("2026-06-30", caliber.getEffectiveTo());
        assertEquals("王五", caliber.getOwner());
        assertEquals("non-additive", caliber.getAdditive());
    }

    @Test
    void 新增口径备注显式传入则保留() {
        IndCaliberPayload payload = new IndCaliberPayload();
        payload.setName("新口径");
        payload.setNote("说明");
        IndCaliber caliber = new IndCaliber();
        caliber.initAsNew(payload);
        assertEquals("说明", caliber.getNote());
        assertNull(caliber.getVersion());
    }
}