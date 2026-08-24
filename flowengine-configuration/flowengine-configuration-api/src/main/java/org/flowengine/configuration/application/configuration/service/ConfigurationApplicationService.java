package org.flowengine.configuration.application.configuration.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.configuration.domain.model.configuration.aggregate.ConfigGroup;
import org.flowengine.configuration.domain.model.configuration.aggregate.ConfigItem;
import org.flowengine.configuration.domain.service.configuration.ConfigurationDomainService;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 配置应用服务
 * <p>
 * 封装系统配置相关的业务用例，负责事务管理和用例编排。
 * Domain Service处理业务逻辑，Application Service处理事务边界。
 * </p>
 *
 * @author 陈伟华 Team
 */
@Slf4j
@RequiredArgsConstructor
public class ConfigurationApplicationService {

    private final ConfigurationDomainService domainService;

    // ==================== 配置项操作（需要事务） ====================

    /**
     * 创建配置项
     */
    @Transactional(rollbackFor = Exception.class)
    public ConfigItem createConfig(String configKey, String configName, String configValue,
                                   String configType, String groupCode, String description,
                                   Boolean isEncrypted, Long createBy, String tenantId) {
        log.info("[ConfigurationApplicationService] 创建配置项, configKey={}", configKey);
        return domainService.createConfig(configKey, configName, configValue, configType,
            groupCode, description, isEncrypted, createBy, tenantId);
    }

    /**
     * 更新配置项
     */
    @Transactional(rollbackFor = Exception.class)
    public ConfigItem updateConfig(String configKey, String configValue, String description,
                                    Long updateBy) {
        log.info("[ConfigurationApplicationService] 更新配置项, configKey={}", configKey);
        return domainService.updateConfig(configKey, configValue, description, updateBy);
    }

    /**
     * 删除配置项
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(String configKey, Long operatorId) {
        log.info("[ConfigurationApplicationService] 删除配置项, configKey={}", configKey);
        domainService.deleteConfig(configKey, operatorId);
    }

    /**
     * 批量更新配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateConfigs(Map<String, String> configMap, Long updateBy) {
        log.info("[ConfigurationApplicationService] 批量更新配置, count={}", configMap.size());
        domainService.batchUpdateConfigs(configMap, updateBy);
    }

    /**
     * 重置配置到默认值
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetConfig(String configKey, Long operatorId) {
        log.info("[ConfigurationApplicationService] 重置配置, configKey={}", configKey);
        domainService.resetConfig(configKey, operatorId);
    }

    // ==================== 配置分组操作（需要事务） ====================

    /**
     * 创建配置分组
     */
    @Transactional(rollbackFor = Exception.class)
    public ConfigGroup createGroup(String groupCode, String groupName, String description,
                                   String icon, Long createBy, String tenantId) {
        log.info("[ConfigurationApplicationService] 创建配置分组, groupCode={}", groupCode);
        return domainService.createGroup(groupCode, groupName, description,
            icon, createBy, tenantId);
    }

    /**
     * 更新配置分组
     */
    @Transactional(rollbackFor = Exception.class)
    public ConfigGroup updateGroup(String groupCode, String groupName, String description,
                                    String icon, Long updateBy) {
        log.info("[ConfigurationApplicationService] 更新配置分组, groupCode={}", groupCode);
        return domainService.updateGroup(groupCode, groupName, description, icon, updateBy);
    }

    /**
     * 删除配置分组
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteGroup(String groupCode, Long operatorId) {
        log.info("[ConfigurationApplicationService] 删除配置分组, groupCode={}", groupCode);
        domainService.deleteGroup(groupCode, operatorId);
    }

    // ==================== 查询方法（无需事务） ====================

    /**
     * 获取配置值
     */
    public String getConfigValue(String configKey) {
        return domainService.getConfigValue(configKey);
    }

    /**
     * 获取配置项
     */
    public ConfigItem getConfig(String configKey) {
        return domainService.getConfig(configKey);
    }

    /**
     * 获取分组下的所有配置
     */
    public List<ConfigItem> getConfigsByGroup(String groupCode) {
        return domainService.getConfigsByGroup(groupCode);
    }

    /**
     * 获取所有可见配置
     */
    public List<ConfigItem> getAllVisibleConfigs() {
        return domainService.getAllVisibleConfigs();
    }

    /**
     * 批量获取配置值
     */
    public Map<String, String> getConfigValues(List<String> configKeys) {
        return domainService.getConfigValues(configKeys);
    }

    /**
     * 获取所有分组
     */
    public List<ConfigGroup> getAllGroups() {
        return domainService.getAllGroups();
    }

    /**
     * 获取可见的分组
     */
    public List<ConfigGroup> getVisibleGroups() {
        return domainService.getVisibleGroups();
    }

    /**
     * 获取分组详情（含配置项）
     */
    public ConfigGroup getGroupDetail(String groupCode) {
        return domainService.getGroupDetail(groupCode);
    }
}
