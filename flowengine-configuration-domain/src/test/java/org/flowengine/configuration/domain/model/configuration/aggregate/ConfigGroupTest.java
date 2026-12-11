package org.flowengine.configuration.domain.model.configuration.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置分组聚合根单元测试。
 * 锁定创建校验顺序与文案、缺省可见/排序、配置项归属继承、更新空值不覆盖、计数 null 安全。
 */
@Tag("dev")
@Tag("local")
class ConfigGroupTest {

    @Test
    void create_编码校验顺序与文案逐字() {
        assertEquals("分组编码不能为空", assertThrows(IllegalArgumentException.class,
                () -> ConfigGroup.create(null, "名", null, null, 1L, "t")).getMessage());
        assertEquals("分组编码不能为空", assertThrows(IllegalArgumentException.class,
                () -> ConfigGroup.create("  ", "名", null, null, 1L, "t")).getMessage());
        assertEquals("分组编码不能超过50个字符", assertThrows(IllegalArgumentException.class,
                () -> ConfigGroup.create("A".repeat(51), "名", null, null, 1L, "t")).getMessage());
        assertEquals("分组编码必须以大写字母开头，只能包含大写字母、数字和下划线", assertThrows(IllegalArgumentException.class,
                () -> ConfigGroup.create("lower", "名", null, null, 1L, "t")).getMessage());
    }

    @Test
    void create_名称校验文案逐字() {
        assertEquals("分组名称不能为空", assertThrows(IllegalArgumentException.class,
                () -> ConfigGroup.create("G_A", null, null, null, 1L, "t")).getMessage());
        assertEquals("分组名称不能超过100个字符", assertThrows(IllegalArgumentException.class,
                () -> ConfigGroup.create("G_A", "名".repeat(101), null, null, 1L, "t")).getMessage());
    }

    @Test
    void create_缺省可见排序与标识() {
        ConfigGroup group = ConfigGroup.create("G_A", "分组", "描述", "icon", 1L, "t");

        assertEquals(1, group.getIsVisible());
        assertEquals(0, group.getSortOrder());
        assertEquals(32, group.getGroupId().length());
        assertTrue(group.isVisible());
        assertEquals(0, group.getConfigItemCount());
    }

    @Test
    void addConfigItem_null拒绝与归属继承() {
        ConfigGroup group = ConfigGroup.create("G_A", "分组", null, null, 1L, "t");
        assertEquals("配置项不能为空", assertThrows(IllegalArgumentException.class,
                () -> group.addConfigItem(null)).getMessage());

        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "OTHER", 1L, "t");
        group.addConfigItem(item);

        assertEquals("G_A", item.getGroupCode());
        assertEquals(1, group.getConfigItemCount());
    }

    @Test
    void update_空名称与null字段不覆盖() {
        ConfigGroup group = ConfigGroup.create("G_A", "原名", "原描述", "原图标", 1L, "t");

        group.update("  ", null, null);

        assertEquals("原名", group.getGroupName());
        assertEquals("原描述", group.getDescription());
        assertEquals("原图标", group.getIcon());

        group.update("新名", "新描述", "新图标");
        assertEquals("新名", group.getGroupName());
        assertEquals("新描述", group.getDescription());
        assertEquals("新图标", group.getIcon());
    }

    @Test
    void getConfigItemCount_null安全() {
        ConfigGroup group = ConfigGroup.create("G_A", "分组", null, null, 1L, "t");
        group.setConfigItems(null);

        assertEquals(0, group.getConfigItemCount());
    }

    @Test
    void reorder_null归零与可见性() {
        ConfigGroup group = ConfigGroup.create("G_A", "分组", null, null, 1L, "t");
        group.reorder(7);
        assertEquals(7, group.getSortOrder());
        group.reorder(null);
        assertEquals(0, group.getSortOrder());

        group.setVisible(false);
        assertEquals(0, group.getIsVisible());
        assertFalse(group.isVisible());
    }
}