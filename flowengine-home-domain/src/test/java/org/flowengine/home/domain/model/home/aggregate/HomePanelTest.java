package org.flowengine.home.domain.model.home.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 首页面板聚合根单元测试。
 * 锁定创建缺省（delFlag/tenantCode/双时间同值）、更新 null 覆盖、默认标记只升不降。
 */
@Tag("dev")
@Tag("local")
class HomePanelTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 8, 0);

    @Test
    void 默认判定_仅字面1为默认() {
        assertTrue(HomePanel.builder().isDefault("1").build().isDefaultPanel());
        assertFalse(HomePanel.builder().isDefault("0").build().isDefaultPanel());
        assertFalse(HomePanel.builder().isDefault(null).build().isDefaultPanel());
        assertFalse(HomePanel.builder().isDefault("x").build().isDefaultPanel());
    }

    @Test
    void 创建缺省_非默认面板全字段锁定() {
        HomePanel panel = HomePanel.initForCreate("p1", "名称", "{}", false, "u1", NOW);
        assertNull(panel.getId());
        assertEquals("p1", panel.getPanelCode());
        assertEquals("名称", panel.getPanelName());
        assertEquals("{}", panel.getPanelConfig());
        assertEquals("0", panel.getIsDefault());
        assertEquals("u1", panel.getUserId());
        assertEquals("0", panel.getDelFlag());
        assertEquals("u1", panel.getCreateBy());
        assertEquals("u1", panel.getUpdateBy());
        assertSame(NOW, panel.getCreateTime());
        assertSame(NOW, panel.getUpdateTime());
        assertEquals("", panel.getTenantCode());
    }

    @Test
    void 创建缺省_默认面板置1() {
        HomePanel panel = HomePanel.initForCreate("p1", "名称", "{}", true, "u1", NOW);
        assertEquals("1", panel.getIsDefault());
    }

    @Test
    void 更新_名称配置null同样覆盖() {
        HomePanel panel = HomePanel.initForCreate("p1", "旧名", "{\"old\":1}", false, "u1", NOW);
        LocalDateTime later = NOW.plusHours(1);
        panel.applyUpdate(null, null, false, "u2", later);
        assertNull(panel.getPanelName());
        assertNull(panel.getPanelConfig());
        assertEquals("u2", panel.getUpdateBy());
        assertSame(later, panel.getUpdateTime());
    }

    @Test
    void 更新_默认标记只升不降() {
        HomePanel defaultPanel = HomePanel.initForCreate("p1", "名", "{}", true, "u1", NOW);
        defaultPanel.applyUpdate("新名", "{}", false, "u1", NOW);
        assertEquals("1", defaultPanel.getIsDefault());

        HomePanel normalPanel = HomePanel.initForCreate("p1", "名", "{}", false, "u1", NOW);
        normalPanel.applyUpdate("新名", "{}", false, "u1", NOW);
        assertEquals("0", normalPanel.getIsDefault());
        normalPanel.applyUpdate("新名", "{}", true, "u1", NOW);
        assertEquals("1", normalPanel.getIsDefault());
    }

    @Test
    void 更新_不触碰创建与身份字段() {
        HomePanel panel = HomePanel.initForCreate("p1", "旧名", "{}", false, "u1", NOW);
        panel.applyUpdate("新名", "{\"new\":1}", true, "u2", NOW.plusDays(1));
        assertEquals("p1", panel.getPanelCode());
        assertEquals("u1", panel.getUserId());
        assertEquals("u1", panel.getCreateBy());
        assertSame(NOW, panel.getCreateTime());
        assertEquals("0", panel.getDelFlag());
        assertEquals("", panel.getTenantCode());
        assertEquals("新名", panel.getPanelName());
        assertEquals("{\"new\":1}", panel.getPanelConfig());
    }
}