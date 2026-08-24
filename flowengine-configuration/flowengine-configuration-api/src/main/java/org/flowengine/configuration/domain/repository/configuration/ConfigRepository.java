package org.flowengine.configuration.domain.repository.configuration;

import org.flowengine.configuration.domain.model.configuration.aggregate.ConfigItem;
import org.flowengine.configuration.domain.model.configuration.aggregate.ConfigGroup;

import java.util.List;
import java.util.Optional;

/**
 * 配置仓储接口
 * 定义系统配置的持久化操作
 *
 * @author 陈伟华 Team
 */
public interface ConfigRepository {

    // ==================== ConfigItem 操作 ====================

    /**
     * 根据ID查询配置项
     */
    Optional<ConfigItem> findConfigById(String configId);

    /**
     * 根据配置键查询配置项
     */
    Optional<ConfigItem> findConfigByKey(String configKey);

    /**
     * 根据分组查询配置项列表
     */
    List<ConfigItem> findConfigsByGroup(String groupCode);

    /**
     * 查询所有可见的配置项
     */
    List<ConfigItem> findAllVisibleConfigs();

    /**
     * 保存配置项
     */
    ConfigItem saveConfig(ConfigItem config);

    /**
     * 更新配置项
     */
    ConfigItem updateConfig(ConfigItem config);

    /**
     * 删除配置项
     */
    void deleteConfigById(String configId);

    /**
     * 校验配置键是否存在
     */
    boolean existsByConfigKey(String configKey);

    /**
     * 批量保存配置项
     */
    List<ConfigItem> saveConfigs(List<ConfigItem> configs);

    // ==================== ConfigGroup 操作 ====================

    /**
     * 根据ID查询配置分组
     */
    Optional<ConfigGroup> findGroupById(String groupId);

    /**
     * 根据分组编码查询
     */
    Optional<ConfigGroup> findGroupByCode(String groupCode);

    /**
     * 查询所有配置分组
     */
    List<ConfigGroup> findAllGroups();

    /**
     * 查询可见的配置分组
     */
    List<ConfigGroup> findVisibleGroups();

    /**
     * 保存配置分组
     */
    ConfigGroup saveGroup(ConfigGroup group);

    /**
     * 更新配置分组
     */
    ConfigGroup updateGroup(ConfigGroup group);

    /**
     * 删除配置分组
     */
    void deleteGroupById(String groupId);

    /**
     * 校验分组编码是否存在
     */
    boolean existsByGroupCode(String groupCode);
}
