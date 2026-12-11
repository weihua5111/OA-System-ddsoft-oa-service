package org.flowengine.form.domain.model.aggregate;

import cn.hutool.core.util.StrUtil;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 应用聚合根角标规则测试。
 *
 * <p>「bussProcess + busFlowId 非空白」判定、角标缺省落零、long→int 截断。
 * 实体内空白口径是 hutool StrUtil.isBlank 的逐字复刻（领域层不引 hutool），
 * 全字符表对照测试锁住两者等价，hutool 升级改口径时此处先红。
 */
@Tag("dev")
class AppTest {

    private App app(String linkType, String busFlowId) {
        App app = new App();
        app.setLinkType(linkType);
        app.setBusFlowId(busFlowId);
        return app;
    }

    // ==================== hasProcessBadge ====================

    @Test
    void 角标判定_流程且id有值为真() {
        assertTrue(app("bussProcess", "flow001").hasProcessBadge());
    }

    @Test
    void 角标判定_非流程链接为假() {
        assertFalse(app("link", "flow001").hasProcessBadge());
    }

    @Test
    void 角标判定_linkType为null为假() {
        assertFalse(app(null, "flow001").hasProcessBadge());
    }

    @Test
    void 角标判定_busFlowId为null为假() {
        assertFalse(app("bussProcess", null).hasProcessBadge());
    }

    @Test
    void 角标判定_busFlowId空串为假() {
        assertFalse(app("bussProcess", "").hasProcessBadge());
    }

    @Test
    void 角标判定_busFlowId纯空白为假() {
        assertFalse(app("bussProcess", "   ").hasProcessBadge());
        assertFalse(app("bussProcess", "\t\n").hasProcessBadge());
    }

    @Test
    void 角标判定_全字符表与StrUtil口径一致() {
        // 逐字符对照 hutool 5.8.48 的空白判定（含 NBSP、零宽字符、\0 等边界），
        // 实体的 JDK 复刻必须与 StrUtil.isNotBlank 完全等价
        for (int c = 0; c <= 0xFFFF; c++) {
            String text = String.valueOf((char) c);
            assertEquals(StrUtil.isNotBlank(text), app("bussProcess", text).hasProcessBadge(),
                    "字符 U+" + Integer.toHexString(c) + " 的空白判定与 StrUtil 不一致");
        }
        // 多字符组合：空白夹带可见字符
        assertTrue(app("bussProcess", " \u00a0x\u200c ").hasProcessBadge());
        assertFalse(app("bussProcess", " \u00a0\u200c ").hasProcessBadge());
        // 反直觉口径锁住：hutool 5.8.48 的空白表含 U+200C（零宽非连接符）而不含 U+200B（零宽空格）
        assertTrue(app("bussProcess", "\u200b").hasProcessBadge());
    }

    // ==================== applyBadgeCount ====================

    @Test
    void 角落标_命中流程取计数() {
        App app = app("bussProcess", "flow001");
        app.applyBadgeCount(Map.of("flow001", 5L));
        assertEquals(5, app.getNum());
    }

    @Test
    void 角落标_计数缺失落零() {
        App app = app("bussProcess", "flow999");
        app.applyBadgeCount(Map.of("flow001", 5L));
        assertEquals(0, app.getNum());
    }

    @Test
    void 角落标_非流程应用恒零() {
        App app = app("link", "flow001");
        app.applyBadgeCount(Map.of("flow001", 5L));
        assertEquals(0, app.getNum());
    }

    @Test
    void 角落标_空白busFlowId恒零() {
        App app = app("bussProcess", "  ");
        app.applyBadgeCount(Map.of("  ", 5L));
        assertEquals(0, app.getNum());
    }

    @Test
    void 角落标_长整型按intValue截断() {
        App app = app("bussProcess", "flow001");
        // 2^32 + 5 截断后为 5（存量语义）
        app.applyBadgeCount(Map.of("flow001", 4294967301L));
        assertEquals(5, app.getNum());
    }

    @Test
    void 角落标_空map全零() {
        App process = app("bussProcess", "flow001");
        App link = app("link", null);
        process.applyBadgeCount(Map.of());
        link.applyBadgeCount(Map.of());
        assertEquals(0, process.getNum());
        assertEquals(0, link.getNum());
    }
}