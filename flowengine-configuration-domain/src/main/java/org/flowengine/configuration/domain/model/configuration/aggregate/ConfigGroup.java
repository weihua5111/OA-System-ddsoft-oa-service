package org.flowengine.configuration.domain.model.configuration.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 配置分组聚合根
 * 负责管理配置项的分组
 *
 * @author 陈伟华 Team
 */
@Getter
@Setter
public class ConfigGroup {

    private String groupId;
    private String groupCode;
    private String groupName;
    private String description;
    private String icon;
    private Integer sortOrder;
    private Integer isVisible;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String tenantId;
    private List<ConfigItem> configItems;

    public ConfigGroup() {
        this.configItems = new ArrayList<>();
        this.isVisible = 1;
        this.sortOrder = 0;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建配置分组
     */
    public static ConfigGroup create(String groupCode, String groupName, String description,
                                     String icon, Long createBy, String tenantId) {
        validateGroupCode(groupCode);
        validateGroupName(groupName);

        ConfigGroup group = new ConfigGroup();
        group.groupId = UUID.randomUUID().toString().replace("-", "");
        group.groupCode = groupCode;
        group.groupName = groupName;
        group.description = description;
        group.icon = icon;
        group.createBy = createBy;
        group.tenantId = tenantId;
        group.createTime = LocalDateTime.now();
        group.updateTime = LocalDateTime.now();

        return group;
    }

    /**
     * 添加配置项
     */
    public void addConfigItem(ConfigItem item) {
        if (item == null) {
            throw new IllegalArgumentException("配置项不能为空");
        }
        if (this.configItems == null) {
            this.configItems = new ArrayList<>();
        }
        item.setGroupCode(this.groupCode);
        this.configItems.add(item);
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 移除配置项
     */
    public void removeConfigItem(String configKey) {
        if (this.configItems != null) {
            this.configItems.removeIf(item -> item.getConfigKey().equals(configKey));
            this.updateTime = LocalDateTime.now();
        }
    }

    /**
     * 更新分组信息
     */
    public void update(String groupName, String description, String icon) {
        if (groupName != null && !groupName.trim().isEmpty()) {
            this.groupName = groupName;
        }
        if (description != null) {
            this.description = description;
        }
        if (icon != null) {
            this.icon = icon;
        }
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
     * 排序
     */
    public void reorder(Integer sortOrder) {
        this.sortOrder = sortOrder != null ? sortOrder : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 是否可见
     */
    public boolean isVisible() {
        return this.isVisible == 1;
    }

    /**
     * 获取配置项数量
     */
    public int getConfigItemCount() {
        return this.configItems != null ? this.configItems.size() : 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ConfigGroup that = (ConfigGroup) o;
        return Objects.equals(groupId, that.groupId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(groupId);
    }

    /**
     * 校验分组编码
     */
    private static void validateGroupCode(String groupCode) {
        if (groupCode == null || groupCode.trim().isEmpty()) {
            throw new IllegalArgumentException("分组编码不能为空");
        }
        if (groupCode.length() > 50) {
            throw new IllegalArgumentException("分组编码不能超过50个字符");
        }
        if (!groupCode.matches("^[A-Z][A-Z0-9_]*$")) {
            throw new IllegalArgumentException("分组编码必须以大写字母开头，只能包含大写字母、数字和下划线");
        }
    }

    /**
     * 校验分组名称
     */
    private static void validateGroupName(String groupName) {
        if (groupName == null || groupName.trim().isEmpty()) {
            throw new IllegalArgumentException("分组名称不能为空");
        }
        if (groupName.length() > 100) {
            throw new IllegalArgumentException("分组名称不能超过100个字符");
        }
    }
}
