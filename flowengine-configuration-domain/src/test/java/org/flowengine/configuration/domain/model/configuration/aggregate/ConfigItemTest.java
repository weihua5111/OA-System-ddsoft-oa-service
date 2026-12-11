package org.flowengine.configuration.domain.model.configuration.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 配置项聚合根单元测试。
 * 锁定创建校验顺序与文案、缺省值、系统配置守卫、加密取值分支、更新顺序、加密标记口径。
 */
@Tag("dev")
@Tag("local")
class ConfigItemTest {

    @Test
    void create_键校验顺序与文案逐字() {
        assertEquals("配置键不能为空", assertThrows(IllegalArgumentException.class,
                () -> ConfigItem.create(null, "名", "v", "string", "G", 1L, "t")).getMessage());
        assertEquals("配置键不能为空", assertThrows(IllegalArgumentException.class,
                () -> ConfigItem.create("  ", "名", "v", "string", "G", 1L, "t")).getMessage());
        assertEquals("配置键不能超过100个字符", assertThrows(IllegalArgumentException.class,
                () -> ConfigItem.create("A".repeat(101), "名", "v", "string", "G", 1L, "t")).getMessage());
        assertEquals("配置键必须以大写字母开头，只能包含大写字母、数字和下划线", assertThrows(IllegalArgumentException.class,
                () -> ConfigItem.create("lower", "名", "v", "string", "G", 1L, "t")).getMessage());
        assertEquals("配置键必须以大写字母开头，只能包含大写字母、数字和下划线", assertThrows(IllegalArgumentException.class,
                () -> ConfigItem.create("1ABC", "名", "v", "string", "G", 1L, "t")).getMessage());
    }

    @Test
    void create_名称校验文案逐字() {
        assertEquals("配置名称不能为空", assertThrows(IllegalArgumentException.class,
                () -> ConfigItem.create("KEY_A", null, "v", "string", "G", 1L, "t")).getMessage());
        assertEquals("配置名称不能超过100个字符", assertThrows(IllegalArgumentException.class,
                () -> ConfigItem.create("KEY_A", "名".repeat(101), "v", "string", "G", 1L, "t")).getMessage());
    }

    @Test
    void create_缺省值与标识() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");

        assertEquals(0, item.getIsSystem());
        assertEquals(0, item.getIsEncrypted());
        assertEquals(1, item.getIsVisible());
        assertEquals(0, item.getSortOrder());
        assertEquals(32, item.getConfigId().length());
        assertNotNull(item.getCreateTime());
        assertNotNull(item.getUpdateTime());
        assertEquals("string", item.getConfigType());
    }

    @Test
    void updateValue_系统配置守卫文案() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");
        item.setAsSystem();

        assertEquals("系统配置项不允许直接修改", assertThrows(IllegalStateException.class,
                () -> item.updateValue("v2")).getMessage());
    }

    @Test
    void batchUpdate_系统配置跳过值但描述排序仍生效() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");
        item.setAsSystem();

        item.batchUpdate("v2", "描述", 5);

        assertEquals("v", item.getConfigValue());
        assertEquals("描述", item.getDescription());
        assertEquals(5, item.getSortOrder());
    }

    @Test
    void batchUpdate_非系统配置null值不覆盖() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");

        item.batchUpdate(null, null, null);

        assertEquals("v", item.getConfigValue());
        assertEquals(0, item.getSortOrder());

        item.batchUpdate("v2", null, null);
        assertEquals("v2", item.getConfigValue());
    }

    @Test
    void requireDeletable_系统配置文案逐字() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");
        item.requireDeletable();
        item.setAsSystem();

        assertEquals("系统配置项不允许删除", assertThrows(IllegalStateException.class,
                item::requireDeletable).getMessage());
    }

    @Test
    void requireResettable_系统配置文案逐字() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");
        item.requireResettable();
        item.setAsSystem();

        assertEquals("系统配置项不允许重置", assertThrows(IllegalStateException.class,
                item::requireResettable).getMessage());
    }

    @Test
    void resolveEffectiveValue_加密与非加密() {
        ConfigItem plain = ConfigItem.create("KEY_P", "名", "plain", "string", "G", 1L, "t");
        ConfigItem encrypted = ConfigItem.create("KEY_E", "名", "secret", "password", "G", 1L, "t");
        encrypted.setEncrypted(true);

        assertEquals("plain", plain.resolveEffectiveValue());
        assertEquals("secret", encrypted.resolveEffectiveValue());
    }

    @Test
    void applyUpdate_系统守卫先于描述生效() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");
        item.setAsSystem();

        assertThrows(IllegalStateException.class, () -> item.applyUpdate("v2", "描述", 9L));

        assertEquals("v", item.getConfigValue());
        assertNull(item.getDescription());
    }

    @Test
    void applyUpdate_描述null不覆盖_操作人落库() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");
        item.setDescription("旧描述");

        item.applyUpdate("v2", null, 9L);

        assertEquals("v2", item.getConfigValue());
        assertEquals("旧描述", item.getDescription());
        assertEquals(9L, item.getUpdateBy());
    }

    @Test
    void applyEncryptionFlag_仅TRUE置1() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");

        item.applyEncryptionFlag(null);
        assertEquals(0, item.getIsEncrypted());
        item.applyEncryptionFlag(false);
        assertEquals(0, item.getIsEncrypted());
        item.applyEncryptionFlag(true);
        assertEquals(1, item.getIsEncrypted());
    }

    @Test
    void reorder_null归零() {
        ConfigItem item = ConfigItem.create("KEY_A", "名", "v", "string", "G", 1L, "t");
        item.reorder(5);
        assertEquals(5, item.getSortOrder());

        item.reorder(null);
        assertEquals(0, item.getSortOrder());
    }
}