package org.flowengine.domain.model.form.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 表单设计内容聚合根规则测试。
 *
 * <p>保存校验文案与顺序（IAE）、发布内容校验（ISE、trim 口径）、
 * 版本缺省与显式版本路由。
 */
@Tag("dev")
class FormDesignContentTest {

    // ==================== requireSavable ====================

    @Test
    void 保存校验_formId为空先报formId() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> FormDesignContent.requireSavable(null, null));
        assertEquals("formId 不能为空", e.getMessage());
    }

    @Test
    void 保存校验_内容null报内容文案() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> FormDesignContent.requireSavable(1, null));
        assertEquals("formContent 不能为空", e.getMessage());
    }

    @Test
    void 保存校验_内容空串报内容文案() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> FormDesignContent.requireSavable(1, ""));
        assertEquals("formContent 不能为空", e.getMessage());
    }

    @Test
    void 保存校验_纯空白内容放行() {
        // 保存校验是 isEmpty 口径（与发布的 trim 口径刻意不同），空白串可保存
        assertDoesNotThrow(() -> FormDesignContent.requireSavable(1, "   "));
    }

    @Test
    void 保存校验_合法放行() {
        assertDoesNotThrow(() -> FormDesignContent.requireSavable(1, "{}"));
    }

    // ==================== resolveVersion ====================

    @Test
    void 版本缺省_null落1() {
        assertEquals(1, FormDesignContent.resolveVersion(null));
    }

    @Test
    void 版本缺省_显式版本原样() {
        assertEquals(5, FormDesignContent.resolveVersion(5));
    }

    @Test
    void 版本缺省_显式0原样不做缺省() {
        assertEquals(0, FormDesignContent.resolveVersion(0));
    }

    // ==================== isExplicitVersion ====================

    @Test
    void 显式版本_null为假() {
        assertFalse(FormDesignContent.isExplicitVersion(null));
    }

    @Test
    void 显式版本_0为假() {
        assertFalse(FormDesignContent.isExplicitVersion(0));
    }

    @Test
    void 显式版本_负数为假() {
        assertFalse(FormDesignContent.isExplicitVersion(-1));
    }

    @Test
    void 显式版本_正数为真() {
        assertTrue(FormDesignContent.isExplicitVersion(1));
        assertTrue(FormDesignContent.isExplicitVersion(99));
    }

    // ==================== requirePublishableContent ====================

    @Test
    void 发布内容_null拒绝文案逐字() {
        FormDesignContent content = FormDesignContent.create(1, 1, null);
        IllegalStateException e = assertThrows(IllegalStateException.class, content::requirePublishableContent);
        assertEquals("表单 JSON 内容为空，无法发布", e.getMessage());
    }

    @Test
    void 发布内容_全空白拒绝() {
        FormDesignContent content = FormDesignContent.create(1, 1, " \t\n ");
        assertThrows(IllegalStateException.class, content::requirePublishableContent);
    }

    @Test
    void 发布内容_空串拒绝() {
        FormDesignContent content = FormDesignContent.create(1, 1, "");
        assertThrows(IllegalStateException.class, content::requirePublishableContent);
    }

    @Test
    void 发布内容_有内容放行() {
        FormDesignContent content = FormDesignContent.create(1, 1, "{\"rule\":[]}");
        assertDoesNotThrow(content::requirePublishableContent);
    }
}