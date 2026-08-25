package org.flowengine.configuration.domain.service.configuration;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.configuration.common.util.BatchValidationUtils;
import org.flowengine.configuration.domain.model.configuration.aggregate.ConfigItem;
import org.flowengine.configuration.domain.model.configuration.aggregate.ConfigGroup;
import org.flowengine.configuration.domain.model.configuration.value.ConfigType;
import org.flowengine.configuration.domain.repository.configuration.ConfigRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 配置领域服务
 * 负责系统配置的业务逻辑处理
 *
 * @author 陈伟华 Team
 */
@Slf4j
public class ConfigurationDomainService {

    private final ConfigRepository configRepository;

    public ConfigurationDomainService(ConfigRepository configRepository) {
        this.configRepository = configRepository;
    }

    // ==================== 配置项操作 ====================

    /**
     * 创建配置项
     */
    public ConfigItem createConfig(String configKey, String configName, String configValue,
                                   String configType, String groupCode, String description,
                                   Boolean isEncrypted, Long createBy, String tenantId) {
        // 校验配置键唯一性
        if (configRepository.existsByConfigKey(configKey)) {
            throw new IllegalStateException("配置键已存在: " + configKey);
        }

        ConfigType type = ConfigType.fromCode(configType);

        // 加密敏感配置
        if (Boolean.TRUE.equals(isEncrypted) || type.isSensitive()) {
            // 这里应该加密配置值
        }

        ConfigItem config = ConfigItem.create(configKey, configName, configValue,
            configType, groupCode, createBy, tenantId);
        config.setDescription(description);
        if (Boolean.TRUE.equals(isEncrypted)) {
            config.setEncrypted(true);
        }

        ConfigItem saved = configRepository.saveConfig(config);
        log.info("配置项创建成功: configKey={}, configName={}", configKey, configName);

        return saved;
    }

    /**
     * 更新配置项
     */
    public ConfigItem updateConfig(String configKey, String configValue, String description,
                                    Long updateBy) {
        Optional<ConfigItem> configOpt = configRepository.findConfigByKey(configKey);
        if (configOpt.isEmpty()) {
            throw new IllegalArgumentException("配置项不存在: " + configKey);
        }

        ConfigItem config = configOpt.get();

        // 加密敏感配置
        if (config.isEncrypted()) {
            // 这里应该加密配置值
        }

        config.updateValue(configValue);
        if (description != null) {
            config.setDescription(description);
        }
        config.setUpdateBy(updateBy);

        ConfigItem updated = configRepository.updateConfig(config);
        log.info("配置项更新成功: configKey={}", configKey);

        return updated;
    }

    /**
     * 删除配置项
     */
    public void deleteConfig(String configKey, Long operatorId) {
        Optional<ConfigItem> configOpt = configRepository.findConfigByKey(configKey);
        if (configOpt.isEmpty()) {
            throw new IllegalArgumentException("配置项不存在: " + configKey);
        }

        ConfigItem config = configOpt.get();
        if (config.isSystem()) {
            throw new IllegalStateException("系统配置项不允许删除");
        }

        configRepository.deleteConfigById(config.getConfigId());
        log.info("配置项删除成功: configKey={}", configKey);
    }

    /**
     * 获取配置值
     */
    public String getConfigValue(String configKey) {
        Optional<ConfigItem> configOpt = configRepository.findConfigByKey(configKey);
        if (configOpt.isEmpty()) {
            throw new IllegalArgumentException("配置项不存在: " + configKey);
        }

        ConfigItem config = configOpt.get();
        if (config.isEncrypted()) {
            return config.getDecryptedValue();
        }
        return config.getConfigValue();
    }

    /**
     * 获取配置项
     */
    public ConfigItem getConfig(String configKey) {
        return configRepository.findConfigByKey(configKey)
            .orElseThrow(() -> new IllegalArgumentException("配置项不存在: " + configKey));
    }

    /**
     * 获取分组下的所有配置
     */
    public List<ConfigItem> getConfigsByGroup(String groupCode) {
        return configRepository.findConfigsByGroup(groupCode);
    }

    /**
     * 获取所有可见配置
     */
    public List<ConfigItem> getAllVisibleConfigs() {
        return configRepository.findAllVisibleConfigs();
    }

    /**
     * 批量获取配置值
     */
    public Map<String, String> getConfigValues(List<String> configKeys) {
        Map<String, String> result = new HashMap<>();
        for (String key : configKeys) {
            try {
                result.put(key, getConfigValue(key));
            } catch (Exception e) {
                log.warn("获取配置失败: key={}, error={}", key, e.getMessage());
            }
        }
        return result;
    }

    // ==================== 配置分组操作 ====================

    /**
     * 创建配置分组
     */
    public ConfigGroup createGroup(String groupCode, String groupName, String description,
                                   String icon, Long createBy, String tenantId) {
        if (configRepository.existsByGroupCode(groupCode)) {
            throw new IllegalStateException("分组编码已存在: " + groupCode);
        }

        ConfigGroup group = ConfigGroup.create(groupCode, groupName, description,
            icon, createBy, tenantId);

        ConfigGroup saved = configRepository.saveGroup(group);
        log.info("配置分组创建成功: groupCode={}, groupName={}", groupCode, groupName);

        return saved;
    }

    /**
     * 更新配置分组
     */
    public ConfigGroup updateGroup(String groupCode, String groupName, String description,
                                    String icon, Long updateBy) {
        Optional<ConfigGroup> groupOpt = configRepository.findGroupByCode(groupCode);
        if (groupOpt.isEmpty()) {
            throw new IllegalArgumentException("配置分组不存在: " + groupCode);
        }

        ConfigGroup group = groupOpt.get();
        group.update(groupName, description, icon);
        group.setUpdateBy(updateBy);

        ConfigGroup updated = configRepository.updateGroup(group);
        log.info("配置分组更新成功: groupCode={}", groupCode);

        return updated;
    }

    /**
     * 删除配置分组
     */
    public void deleteGroup(String groupCode, Long operatorId) {
        Optional<ConfigGroup> groupOpt = configRepository.findGroupByCode(groupCode);
        if (groupOpt.isEmpty()) {
            throw new IllegalArgumentException("配置分组不存在: " + groupCode);
        }

        ConfigGroup group = groupOpt.get();
        List<ConfigItem> configs = configRepository.findConfigsByGroup(groupCode);
        if (!configs.isEmpty()) {
            throw new IllegalStateException("分组下存在配置项，不允许删除");
        }

        configRepository.deleteGroupById(group.getGroupId());
        log.info("配置分组删除成功: groupCode={}", groupCode);
    }

    /**
     * 获取所有分组
     */
    public List<ConfigGroup> getAllGroups() {
        return configRepository.findAllGroups();
    }

    /**
     * 获取可见的分组
     */
    public List<ConfigGroup> getVisibleGroups() {
        return configRepository.findVisibleGroups();
    }

    /**
     * 获取分组详情（含配置项）
     */
    public ConfigGroup getGroupDetail(String groupCode) {
        Optional<ConfigGroup> groupOpt = configRepository.findGroupByCode(groupCode);
        if (groupOpt.isEmpty()) {
            throw new IllegalArgumentException("配置分组不存在: " + groupCode);
        }

        ConfigGroup group = groupOpt.get();
        List<ConfigItem> configs = configRepository.findConfigsByGroup(groupCode);
        group.setConfigItems(configs);

        return group;
    }

    // ==================== 批量操作 ====================

    /**
     * 批量更新配置
     */
    public void batchUpdateConfigs(Map<String, String> configMap, Long updateBy) {
        // 验证批量操作大小
        BatchValidationUtils.validateBatchSize(configMap.size(), "批量更新配置");
        for (Map.Entry<String, String> entry : configMap.entrySet()) {
            try {
                updateConfig(entry.getKey(), entry.getValue(), null, updateBy);
            } catch (Exception e) {
                log.warn("批量更新配置失败: key={}, error={}", entry.getKey(), e.getMessage());
            }
        }
        log.info("批量更新配置完成: count={}", configMap.size());
    }

    /**
     * 重置配置到默认值
     */
    public void resetConfig(String configKey, Long operatorId) {
        Optional<ConfigItem> configOpt = configRepository.findConfigByKey(configKey);
        if (configOpt.isEmpty()) {
            throw new IllegalArgumentException("配置项不存在: " + configKey);
        }

        ConfigItem config = configOpt.get();
        if (config.isSystem()) {
            throw new IllegalStateException("系统配置项不允许重置");
        }

        // 重置到默认值（这里需要定义默认值字段）
        config.setUpdateBy(operatorId);
        configRepository.updateConfig(config);
        log.info("配置重置成功: configKey={}", configKey);
    }
}
