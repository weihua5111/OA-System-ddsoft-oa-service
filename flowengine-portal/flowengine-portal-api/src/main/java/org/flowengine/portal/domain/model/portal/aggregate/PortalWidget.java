package org.flowengine.portal.domain.model.portal.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * 门户组件聚合根
 * 负责管理门户页面的组件配置
 *
 * @author 陈伟华 Team
 */
@Getter
@Setter
public class PortalWidget {

    private String widgetId;
    private String pageId;
    private String widgetCode;
    private String widgetName;
    private String widgetType;
    private String configJson;
    private String dataSource;
    private String layoutPosition;
    private Integer span;
    private Integer sortOrder;
    private Integer isVisible;
    private Integer cacheEnabled;
    private Integer cacheTime;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public PortalWidget() {
        this.isVisible = 1;
        this.cacheEnabled = 0;
        this.cacheTime = 300;
        this.sortOrder = 0;
        this.delFlag = 0;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建门户组件
     */
    public static PortalWidget create(String pageId, String widgetCode, String widgetName,
                                       String widgetType, String dataSource, Long createBy) {
        validateWidgetCode(widgetCode);
        validateWidgetName(widgetName);

        PortalWidget widget = new PortalWidget();
        widget.widgetId = UUID.randomUUID().toString().replace("-", "");
        widget.pageId = pageId;
        widget.widgetCode = widgetCode;
        widget.widgetName = widgetName;
        widget.widgetType = widgetType;
        widget.dataSource = dataSource;
        widget.createBy = createBy;
        widget.createTime = LocalDateTime.now();
        widget.updateTime = LocalDateTime.now();

        return widget;
    }

    /**
     * 更新配置
     */
    public void updateConfig(String configJson) {
        this.configJson = configJson;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新数据源
     */
    public void updateDataSource(String dataSource) {
        this.dataSource = dataSource;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置布局
     */
    public void setLayout(String layoutPosition, Integer span) {
        this.layoutPosition = layoutPosition;
        this.span = span != null ? span : 12;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 显示/隐藏组件
     */
    public void setVisible(boolean visible) {
        this.isVisible = visible ? 1 : 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 启用/禁用缓存
     */
    public void setCacheEnabled(boolean enabled, Integer cacheTime) {
        this.cacheEnabled = enabled ? 1 : 0;
        this.cacheTime = cacheTime != null ? cacheTime : 300;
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
     * 是否启用缓存
     */
    public boolean isCacheEnabled() {
        return this.cacheEnabled == 1;
    }

    /**
     * 是否已删除
     */
    public boolean isDeleted() {
        return this.delFlag == 1;
    }

    /**
     * 标记删除
     */
    public void markDeleted() {
        this.delFlag = 1;
        this.updateTime = LocalDateTime.now();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PortalWidget that = (PortalWidget) o;
        return Objects.equals(widgetId, that.widgetId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(widgetId);
    }

    /**
     * 校验组件编码
     */
    private static void validateWidgetCode(String widgetCode) {
        if (widgetCode == null || widgetCode.trim().isEmpty()) {
            throw new IllegalArgumentException("组件编码不能为空");
        }
        if (widgetCode.length() > 50) {
            throw new IllegalArgumentException("组件编码不能超过50个字符");
        }
    }

    /**
     * 校验组件名称
     */
    private static void validateWidgetName(String widgetName) {
        if (widgetName == null || widgetName.trim().isEmpty()) {
            throw new IllegalArgumentException("组件名称不能为空");
        }
        if (widgetName.length() > 100) {
            throw new IllegalArgumentException("组件名称不能超过100个字符");
        }
    }
}
