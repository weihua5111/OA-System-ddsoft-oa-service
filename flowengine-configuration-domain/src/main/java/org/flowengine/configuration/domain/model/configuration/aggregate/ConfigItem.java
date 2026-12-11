package org.flowengine.configuration.domain.model.configuration.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * 配置项聚合根
 * 负责管理系统配置项的定义和管理
 *
 */
@Getter
@Setter
public class ConfigItem {

    private String configId;
    private String configKey;
    private String configName;
    private String configValue;
    private String configType;
    private String groupCode;
    private String category;
    private String description;
    private Integer isSystem;
    private Integer isEncrypted;
    private Integer isVisible;
    private Integer sortOrder;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String tenantId;

    public ConfigItem() {
        this.isSystem = 0;
        this.isEncrypted = 0;
        this.isVisible = 1;
        this.sortOrder = 0;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建配置项
     */
    public static ConfigItem create(String configKey, String configName, String configValue,
                                    String configType, String groupCode, Long createBy, String tenantId) {
        validateConfigKey(configKey);
        validateConfigName(configName);

        ConfigItem config = new ConfigItem();
        config.configId = UUID.randomUUID().toString().replace("-", "");
        config.configKey = configKey;
        config.configName = configName;
        config.configValue = configValue;
        config.configType = configType;
        config.groupCode = groupCode;
        config.createBy = createBy;
        config.tenantId = tenantId;
        config.createTime = LocalDateTime.now();
        config.updateTime = LocalDateTime.now();

        return config;
    }

    /**
     * 更新配置值
     */
    public void updateValue(String configValue) {
        if (this.isSystem == 1) {
            throw new IllegalStateException("系统配置项不允许直接修改");
        }
        this.configValue = configValue;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 批量更新
     */
    public void batchUpdate(String configValue, String description, Integer sortOrder) {
        if (this.isSystem == 0) {
            if (configValue != null) {
                this.configValue = configValue;
            }
        }
        if (description != null) {
            this.description = description;
        }
        if (sortOrder != null) {
            this.sortOrder = sortOrder;
        }
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置加密
     */
    public void setEncrypted(boolean encrypted) {
        this.isEncrypted = encrypted ? 1 : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置可见性
     */
    public void setVisible(boolean visible) {
        this.isVisible = visible ? 1 : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置系统配置
     */
    public void setAsSystem() {
        this.isSystem = 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 排序
     */
    public void reorder(Integer sortOrder) {
        this.sortOrder = sortOrder != null ? sortOrder : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 是否为系统配置
     */
    public boolean isSystem() {
        return this.isSystem == 1;
    }

    /**
     * 是否加密
     */
    public boolean isEncrypted() {
        return this.isEncrypted == 1;
    }

    /**
     * 是否可见
     */
    public boolean isVisible() {
        return this.isVisible == 1;
    }

    /**
     * 获取解密后的值
     */
    public String getDecryptedValue() {
        if (!isEncrypted() || configValue == null) {
            return configValue;
        }
        // 这里应该使用加密工具解密
        return configValue;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ConfigItem that = (ConfigItem) o;
        return Objects.equals(configId, that.configId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(configId);
    }

    /**
     * 校验配置键
     */
    private static void validateConfigKey(String configKey) {
        if (configKey == null || configKey.trim().isEmpty()) {
            throw new IllegalArgumentException("配置键不能为空");
        }
        if (configKey.length() > 100) {
            throw new IllegalArgumentException("配置键不能超过100个字符");
        }
        if (!configKey.matches("^[A-Z][A-Z0-9_]*$")) {
            throw new IllegalArgumentException("配置键必须以大写字母开头，只能包含大写字母、数字和下划线");
        }
    }

    /**
     * 校验配置名称
     */
    private static void validateConfigName(String configName) {
        if (configName == null || configName.trim().isEmpty()) {
            throw new IllegalArgumentException("配置名称不能为空");
        }
        if (configName.length() > 100) {
            throw new IllegalArgumentException("配置名称不能超过100个字符");
        }
    }

    /** 删除守卫：系统配置项不允许删除 */
    public void requireDeletable() {
        if (isSystem()) {
            throw new IllegalStateException("系统配置项不允许删除");
        }
    }

    /** 重置守卫：系统配置项不允许重置 */
    public void requireResettable() {
        if (isSystem()) {
            throw new IllegalStateException("系统配置项不允许重置");
        }
    }

    /** 取值：加密项走解密分支，否则原值 */
    public String resolveEffectiveValue() {
        if (isEncrypted()) {
            return getDecryptedValue();
        }
        return getConfigValue();
    }

    /** 更新配置值与描述：系统配置守卫先行（updateValue），描述 null 不覆盖，最后落操作人 */
    public void applyUpdate(String configValue, String description, Long updateBy) {
        updateValue(configValue);
        if (description != null) {
            setDescription(description);
        }
        setUpdateBy(updateBy);
    }

    /** 加密标记：仅显式 TRUE 置加密，FALSE/null 保持缺省 0 */
    public void applyEncryptionFlag(Boolean isEncrypted) {
        if (Boolean.TRUE.equals(isEncrypted)) {
            setEncrypted(true);
        }
    }
}
