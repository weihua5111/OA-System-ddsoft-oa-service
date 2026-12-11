package org.flowengine.configuration.application.configuration.service;

import org.flowengine.configuration.domain.model.configuration.aggregate.ConfigGroup;
import org.flowengine.configuration.domain.model.configuration.aggregate.ConfigItem;
import org.flowengine.configuration.domain.repository.configuration.ConfigRepository;
import org.flowengine.configuration.domain.service.configuration.ConfigurationDomainService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置项/配置分组用例的行为锁定测试（重构前先写先绿）。
 *
 * <p>锁定 ConfigurationApplicationService → ConfigurationDomainService 链路的
 * <b>当前</b>异常文案与抛出顺序（含「配置键已存在」优先于格式校验、批量校验文案的
 * 双「批量」前缀）、创建缺省、系统配置守卫、加密取值分支、批量容错、
 * 「重置当前不改值」等存量语义。守卫收进 ConfigItem 后本文件一行不改，仍须全绿。
 *
 * <p>仓储用内存替身，按端口注释口径实现；不依赖 Spring 容器。
 */
@Tag("dev")
@Tag("local")
class ConfigurationApplicationServiceBehaviorLockTest {

    private final InMemoryConfigRepository repository = new InMemoryConfigRepository();

    private ConfigurationApplicationService service() {
        return new ConfigurationApplicationService(new ConfigurationDomainService(repository));
    }

    private ConfigItem seed(String key, boolean system, boolean encrypted, String value) {
        ConfigItem item = new ConfigItem();
        item.setConfigId("id-" + key);
        item.setConfigKey(key);
        item.setConfigName("名-" + key);
        item.setConfigValue(value);
        item.setConfigType("string");
        item.setGroupCode("G");
        if (system) {
            item.setAsSystem();
        }
        if (encrypted) {
            item.setEncrypted(true);
        }
        repository.saveConfig(item);
        return item;
    }

    // ==================== 创建配置项 ====================

    @Test
    void 创建_键已存在时先抛已存在文案_优先于格式校验() {
        seed("BAD KEY", false, false, "v");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service().createConfig("BAD KEY", "名", "v", "string", "G", null, false, 1L, "t"));
        assertEquals("配置键已存在: BAD KEY", ex.getMessage());
    }

    @Test
    void 创建_配置键校验顺序与文案逐字() {
        assertEquals("配置键不能为空", assertThrows(IllegalArgumentException.class,
                () -> service().createConfig(null, "名", "v", "string", "G", null, false, 1L, "t")).getMessage());
        assertEquals("配置键不能为空", assertThrows(IllegalArgumentException.class,
                () -> service().createConfig("   ", "名", "v", "string", "G", null, false, 1L, "t")).getMessage());
        assertEquals("配置键不能超过100个字符", assertThrows(IllegalArgumentException.class,
                () -> service().createConfig("A".repeat(101), "名", "v", "string", "G", null, false, 1L, "t")).getMessage());
        assertEquals("配置键必须以大写字母开头，只能包含大写字母、数字和下划线", assertThrows(IllegalArgumentException.class,
                () -> service().createConfig("lower", "名", "v", "string", "G", null, false, 1L, "t")).getMessage());
        assertEquals("配置键必须以大写字母开头，只能包含大写字母、数字和下划线", assertThrows(IllegalArgumentException.class,
                () -> service().createConfig("A-B", "名", "v", "string", "G", null, false, 1L, "t")).getMessage());
    }

    @Test
    void 创建_配置名称校验文案逐字() {
        assertEquals("配置名称不能为空", assertThrows(IllegalArgumentException.class,
                () -> service().createConfig("KEY_A", null, "v", "string", "G", null, false, 1L, "t")).getMessage());
        assertEquals("配置名称不能超过100个字符", assertThrows(IllegalArgumentException.class,
                () -> service().createConfig("KEY_A", "名".repeat(101), "v", "string", "G", null, false, 1L, "t")).getMessage());
    }

    @Test
    void 创建_缺省值与原始类型码保留_加密标记TRUE落1() {
        ConfigItem created = service().createConfig("KEY_A", "名", "v", "bogus", "G", "描述", true, 1L, "t");

        assertEquals("KEY_A", created.getConfigKey());
        assertEquals("bogus", created.getConfigType());
        assertEquals("描述", created.getDescription());
        assertEquals(0, created.getIsSystem());
        assertEquals(1, created.getIsEncrypted());
        assertEquals(1, created.getIsVisible());
        assertEquals(0, created.getSortOrder());
        assertEquals(1L, created.getCreateBy());
        assertEquals("t", created.getTenantId());
        assertNotNull(created.getConfigId());
        assertEquals(32, created.getConfigId().length());
        assertNotNull(created.getCreateTime());
        assertNotNull(created.getUpdateTime());
    }

    @Test
    void 创建_未加密标记FALSE或null时缺省0() {
        assertEquals(0, service().createConfig("KEY_F", "名", "v", "string", "G", null, false, 1L, "t").getIsEncrypted());
        assertEquals(0, service().createConfig("KEY_N", "名", "v", "string", "G", null, null, 1L, "t").getIsEncrypted());
    }

    // ==================== 更新 / 删除 / 取值 ====================

    @Test
    void 更新_不存在抛配置项不存在文案() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().updateConfig("NOPE", "v", null, 1L));
        assertEquals("配置项不存在: NOPE", ex.getMessage());
    }

    @Test
    void 更新_系统配置拒绝直接修改文案() {
        seed("SYS_KEY", true, false, "v");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service().updateConfig("SYS_KEY", "v2", null, 1L));
        assertEquals("系统配置项不允许直接修改", ex.getMessage());
    }

    @Test
    void 更新_描述null不覆盖_updateBy落库() {
        ConfigItem item = seed("KEY_U", false, false, "old");
        item.setDescription("旧描述");

        ConfigItem updated = service().updateConfig("KEY_U", "new", null, 9L);

        assertEquals("new", updated.getConfigValue());
        assertEquals("旧描述", updated.getDescription());
        assertEquals(9L, updated.getUpdateBy());

        service().updateConfig("KEY_U", "new2", "新描述", 9L);
        assertEquals("新描述", repository.findConfigByKey("KEY_U").orElseThrow().getDescription());
    }

    @Test
    void 删除_不存在文案与系统配置守卫文案逐字() {
        assertEquals("配置项不存在: NOPE", assertThrows(IllegalArgumentException.class,
                () -> service().deleteConfig("NOPE", 1L)).getMessage());

        seed("SYS_DEL", true, false, "v");
        assertEquals("系统配置项不允许删除", assertThrows(IllegalStateException.class,
                () -> service().deleteConfig("SYS_DEL", 1L)).getMessage());
    }

    @Test
    void 删除_普通配置成功() {
        seed("KEY_D", false, false, "v");

        service().deleteConfig("KEY_D", 1L);

        assertTrue(repository.findConfigByKey("KEY_D").isEmpty());
    }

    @Test
    void 取值_不存在文案逐字() {
        assertEquals("配置项不存在: NOPE", assertThrows(IllegalArgumentException.class,
                () -> service().getConfigValue("NOPE")).getMessage());
        assertEquals("配置项不存在: NOPE", assertThrows(IllegalArgumentException.class,
                () -> service().getConfig("NOPE")).getMessage());
    }

    @Test
    void 取值_加密项走解密分支_当前解密为原值() {
        seed("KEY_E", false, true, "secret");
        seed("KEY_P", false, false, "plain");

        assertEquals("secret", service().getConfigValue("KEY_E"));
        assertEquals("plain", service().getConfigValue("KEY_P"));
    }

    @Test
    void 批量取值_缺失键跳过不中断() {
        seed("KEY_B", false, false, "v");

        Map<String, String> values = service().getConfigValues(List.of("KEY_B", "NOPE"));

        assertEquals(1, values.size());
        assertEquals("v", values.get("KEY_B"));
    }

    // ==================== 批量更新 / 重置 ====================

    @Test
    void 批量更新_数量0文案含双批量前缀() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().batchUpdateConfigs(new LinkedHashMap<>(), 1L));
        assertEquals("批量批量更新配置数量必须大于0", ex.getMessage());
    }

    @Test
    void 批量更新_超过100文案含双批量前缀() {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < 101; i++) {
            map.put("KEY_" + i, "v");
        }

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().batchUpdateConfigs(map, 1L));
        assertEquals("批量批量更新配置数量不能超过100", ex.getMessage());
    }

    @Test
    void 批量更新_单键失败不中断其余() {
        seed("KEY_OK", false, false, "old");
        Map<String, String> map = new LinkedHashMap<>();
        map.put("NOPE", "v");
        map.put("KEY_OK", "new");

        service().batchUpdateConfigs(map, 7L);

        assertEquals("new", repository.findConfigByKey("KEY_OK").orElseThrow().getConfigValue());
        assertEquals(7L, repository.findConfigByKey("KEY_OK").orElseThrow().getUpdateBy());
    }

    @Test
    void 重置_不存在文案与系统配置守卫文案逐字() {
        assertEquals("配置项不存在: NOPE", assertThrows(IllegalArgumentException.class,
                () -> service().resetConfig("NOPE", 1L)).getMessage());

        seed("SYS_R", true, false, "v");
        assertEquals("系统配置项不允许重置", assertThrows(IllegalStateException.class,
                () -> service().resetConfig("SYS_R", 1L)).getMessage());
    }

    @Test
    void 重置_普通配置当前不改值仅落操作人() {
        seed("KEY_R", false, false, "keep");

        service().resetConfig("KEY_R", 8L);

        ConfigItem item = repository.findConfigByKey("KEY_R").orElseThrow();
        assertEquals("keep", item.getConfigValue());
        assertEquals(8L, item.getUpdateBy());
    }

    // ==================== 配置分组 ====================

    @Test
    void 分组创建_编码已存在文案优先于格式校验() {
        ConfigGroup group = new ConfigGroup();
        group.setGroupId("g1");
        group.setGroupCode("BAD CODE");
        repository.saveGroup(group);

        assertEquals("分组编码已存在: BAD CODE", assertThrows(IllegalStateException.class,
                () -> service().createGroup("BAD CODE", "名", null, null, 1L, "t")).getMessage());
    }

    @Test
    void 分组创建_编码与名称校验文案逐字() {
        assertEquals("分组编码不能为空", assertThrows(IllegalArgumentException.class,
                () -> service().createGroup(null, "名", null, null, 1L, "t")).getMessage());
        assertEquals("分组编码不能超过50个字符", assertThrows(IllegalArgumentException.class,
                () -> service().createGroup("A".repeat(51), "名", null, null, 1L, "t")).getMessage());
        assertEquals("分组编码必须以大写字母开头，只能包含大写字母、数字和下划线", assertThrows(IllegalArgumentException.class,
                () -> service().createGroup("lower", "名", null, null, 1L, "t")).getMessage());
        assertEquals("分组名称不能为空", assertThrows(IllegalArgumentException.class,
                () -> service().createGroup("G_A", null, null, null, 1L, "t")).getMessage());
        assertEquals("分组名称不能超过100个字符", assertThrows(IllegalArgumentException.class,
                () -> service().createGroup("G_A", "名".repeat(101), null, null, 1L, "t")).getMessage());
    }

    @Test
    void 分组创建_缺省可见与排序及标识() {
        ConfigGroup group = service().createGroup("G_A", "分组", "描述", "icon", 1L, "t");

        assertEquals(1, group.getIsVisible());
        assertEquals(0, group.getSortOrder());
        assertEquals(32, group.getGroupId().length());
        assertEquals("分组", group.getGroupName());
        assertEquals("描述", group.getDescription());
        assertEquals("icon", group.getIcon());
    }

    @Test
    void 分组更新_不存在文案_空名称与null字段不覆盖() {
        assertEquals("配置分组不存在: NOPE", assertThrows(IllegalArgumentException.class,
                () -> service().updateGroup("NOPE", "名", null, null, 1L)).getMessage());

        ConfigGroup group = service().createGroup("G_U", "原名", "原描述", "原图标", 1L, "t");
        ConfigGroup updated = service().updateGroup("G_U", "  ", null, null, 9L);

        assertEquals("原名", updated.getGroupName());
        assertEquals("原描述", updated.getDescription());
        assertEquals("原图标", updated.getIcon());
        assertEquals(9L, updated.getUpdateBy());
        assertEquals(group.getGroupId(), updated.getGroupId());
    }

    @Test
    void 分组删除_不存在文案与存在配置项拒绝文案() {
        assertEquals("配置分组不存在: NOPE", assertThrows(IllegalArgumentException.class,
                () -> service().deleteGroup("NOPE", 1L)).getMessage());

        service().createGroup("G_D", "分组", null, null, 1L, "t");
        service().createConfig("KEY_G", "名", "v", "string", "G_D", null, false, 1L, "t");
        assertEquals("分组下存在配置项，不允许删除", assertThrows(IllegalStateException.class,
                () -> service().deleteGroup("G_D", 1L)).getMessage());
    }

    @Test
    void 分组删除_空分组成功() {
        service().createGroup("G_E", "分组", null, null, 1L, "t");

        service().deleteGroup("G_E", 1L);

        assertTrue(repository.findGroupByCode("G_E").isEmpty());
    }

    @Test
    void 分组详情_不存在文案_挂载配置项() {
        assertEquals("配置分组不存在: NOPE", assertThrows(IllegalArgumentException.class,
                () -> service().getGroupDetail("NOPE")).getMessage());

        service().createGroup("G_T", "分组", null, null, 1L, "t");
        service().createConfig("KEY_T", "名", "v", "string", "G_T", null, false, 1L, "t");

        ConfigGroup detail = service().getGroupDetail("G_T");

        assertEquals(1, detail.getConfigItemCount());
        assertEquals("KEY_T", detail.getConfigItems().get(0).getConfigKey());
    }

    @Test
    void 查询_可见配置与可见分组及分组下配置() {
        seed("KEY_V", false, false, "v");
        ConfigItem hidden = seed("KEY_H", false, false, "v");
        hidden.setVisible(false);
        repository.updateConfig(hidden);
        service().createGroup("G_V", "可见", null, null, 1L, "t");
        ConfigGroup hiddenGroup = service().createGroup("G_H", "隐藏", null, null, 1L, "t");
        hiddenGroup.setVisible(false);
        repository.updateGroup(hiddenGroup);

        assertEquals(1, service().getAllVisibleConfigs().size());
        assertEquals("KEY_V", service().getAllVisibleConfigs().get(0).getConfigKey());
        assertEquals(1, service().getVisibleGroups().size());
        assertEquals("G_V", service().getVisibleGroups().get(0).getGroupCode());
        assertEquals(2, service().getConfigsByGroup("G").size());
        assertEquals(2, service().getAllGroups().size());
        assertTrue(service().getConfigsByGroup("G_NONE").isEmpty());
    }

    /** 内存替身：按端口注释口径实现键/编码唯一、按分组过滤、可见性过滤 */
    private static final class InMemoryConfigRepository implements ConfigRepository {
        private final Map<String, ConfigItem> itemsByKey = new LinkedHashMap<>();
        private final Map<String, ConfigGroup> groupsByCode = new LinkedHashMap<>();

        @Override
        public Optional<ConfigItem> findConfigById(String configId) {
            return itemsByKey.values().stream().filter(i -> i.getConfigId().equals(configId)).findFirst();
        }

        @Override
        public Optional<ConfigItem> findConfigByKey(String configKey) {
            return Optional.ofNullable(itemsByKey.get(configKey));
        }

        @Override
        public List<ConfigItem> findConfigsByGroup(String groupCode) {
            List<ConfigItem> result = new ArrayList<>();
            for (ConfigItem item : itemsByKey.values()) {
                if (groupCode.equals(item.getGroupCode())) {
                    result.add(item);
                }
            }
            return result;
        }

        @Override
        public List<ConfigItem> findAllVisibleConfigs() {
            List<ConfigItem> result = new ArrayList<>();
            for (ConfigItem item : itemsByKey.values()) {
                if (item.isVisible()) {
                    result.add(item);
                }
            }
            return result;
        }

        @Override
        public ConfigItem saveConfig(ConfigItem config) {
            itemsByKey.put(config.getConfigKey(), config);
            return config;
        }

        @Override
        public ConfigItem updateConfig(ConfigItem config) {
            itemsByKey.put(config.getConfigKey(), config);
            return config;
        }

        @Override
        public void deleteConfigById(String configId) {
            itemsByKey.values().removeIf(i -> i.getConfigId().equals(configId));
        }

        @Override
        public boolean existsByConfigKey(String configKey) {
            return itemsByKey.containsKey(configKey);
        }

        @Override
        public List<ConfigItem> saveConfigs(List<ConfigItem> configs) {
            for (ConfigItem config : configs) {
                saveConfig(config);
            }
            return configs;
        }

        @Override
        public Optional<ConfigGroup> findGroupById(String groupId) {
            return groupsByCode.values().stream().filter(g -> g.getGroupId().equals(groupId)).findFirst();
        }

        @Override
        public Optional<ConfigGroup> findGroupByCode(String groupCode) {
            return Optional.ofNullable(groupsByCode.get(groupCode));
        }

        @Override
        public List<ConfigGroup> findAllGroups() {
            return new ArrayList<>(groupsByCode.values());
        }

        @Override
        public List<ConfigGroup> findVisibleGroups() {
            List<ConfigGroup> result = new ArrayList<>();
            for (ConfigGroup group : groupsByCode.values()) {
                if (group.isVisible()) {
                    result.add(group);
                }
            }
            return result;
        }

        @Override
        public ConfigGroup saveGroup(ConfigGroup group) {
            groupsByCode.put(group.getGroupCode(), group);
            return group;
        }

        @Override
        public ConfigGroup updateGroup(ConfigGroup group) {
            groupsByCode.put(group.getGroupCode(), group);
            return group;
        }

        @Override
        public void deleteGroupById(String groupId) {
            groupsByCode.values().removeIf(g -> g.getGroupId().equals(groupId));
        }

        @Override
        public boolean existsByGroupCode(String groupCode) {
            return groupsByCode.containsKey(groupCode);
        }
    }
}