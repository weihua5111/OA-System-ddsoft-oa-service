package org.flowengine.configuration.domain.model.configuration.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 应用图标实体单元测试：编辑覆盖七字段并落更新审计、新增补落创建审计。
 */
@Tag("dev")
@Tag("local")
class AppIconTest {

    @Test
    void applyEdit_七字段逐一拷贝并落更新审计() {
        AppIcon icon = new AppIcon();

        icon.applyEdit("图标", "iu", "#fff", "ju", "blank", 3, 1, "u1");

        assertEquals("图标", icon.getName());
        assertEquals("iu", icon.getIconUrl());
        assertEquals("#fff", icon.getBackgroundColor());
        assertEquals("ju", icon.getJumpUrl());
        assertEquals("blank", icon.getOpenMode());
        assertEquals(3, icon.getSortOrder());
        assertEquals(1, icon.getStatus());
        assertEquals("u1", icon.getUpdateBy());
        assertNotNull(icon.getUpdateTime());
        assertNull(icon.getCreateBy());
        assertNull(icon.getCreateTime());
    }

    @Test
    void stampCreateAudit_只落创建审计() {
        AppIcon icon = new AppIcon();
        icon.applyEdit("n", null, null, null, null, null, null, "u1");

        icon.stampCreateAudit("u1");

        assertEquals("u1", icon.getCreateBy());
        assertNotNull(icon.getCreateTime());
        assertEquals("u1", icon.getUpdateBy());
    }
}