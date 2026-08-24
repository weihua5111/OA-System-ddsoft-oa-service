package org.flowengine.portal.domain.model.portal.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 门户页面聚合根
 * 负责管理门户页面的完整生命周期
 *
 * @author 陈伟华 Team
 */
@Getter
@Setter
public class PortalPage {

    private String pageId;
    private String pageName;
    private String pageCode;
    private String pageTitle;
    private String description;
    private String layoutConfig;
    private String themeConfig;
    private String backgroundImage;
    private String backgroundColor;
    private Integer pageType;
    private Integer status;
    private Integer isDefault;
    private Integer sortOrder;
    private Long createBy;
    private String createByName;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String tenantId;
    private List<PortalWidget> widgets;

    public PortalPage() {
        this.widgets = new ArrayList<>();
        this.status = 1;
        this.isDefault = 0;
        this.sortOrder = 0;
        this.delFlag = 0;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建门户页面
     */
    public static PortalPage create(String pageName, String pageCode, String pageTitle,
                                    Integer pageType, Long createBy, String tenantId) {
        validatePageName(pageName);
        validatePageCode(pageCode);

        PortalPage page = new PortalPage();
        page.pageId = UUID.randomUUID().toString().replace("-", "");
        page.pageName = pageName;
        page.pageCode = pageCode;
        page.pageTitle = pageTitle;
        page.pageType = pageType;
        page.createBy = createBy;
        page.tenantId = tenantId;
        page.createTime = LocalDateTime.now();
        page.updateTime = LocalDateTime.now();

        return page;
    }

    /**
     * 添加组件
     */
    public void addWidget(PortalWidget widget) {
        if (widget == null) {
            throw new IllegalArgumentException("组件不能为空");
        }
        if (this.widgets == null) {
            this.widgets = new ArrayList<>();
        }
        widget.setSortOrder(this.widgets.size() + 1);
        this.widgets.add(widget);
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 移除组件
     */
    public void removeWidget(String widgetId) {
        if (this.widgets != null) {
            this.widgets.removeIf(w -> w.getWidgetId().equals(widgetId));
            reindexWidgets();
            this.updateTime = LocalDateTime.now();
        }
    }

    /**
     * 重新排序组件
     */
    private void reindexWidgets() {
        if (this.widgets != null) {
            for (int i = 0; i < this.widgets.size(); i++) {
                this.widgets.get(i).setSortOrder(i + 1);
            }
        }
    }

    /**
     * 发布页面
     */
    public void publish() {
        if (this.widgets == null || this.widgets.isEmpty()) {
            throw new IllegalStateException("页面至少需要一个组件才能发布");
        }
        this.status = 2;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 下线页面
     */
    public void offline() {
        this.status = 3;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设为默认页面
     */
    public void setAsDefault() {
        this.isDefault = 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 取消默认页面
     */
    public void cancelDefault() {
        this.isDefault = 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新布局配置
     */
    public void updateLayout(String layoutConfig, String themeConfig) {
        this.layoutConfig = layoutConfig;
        this.themeConfig = themeConfig;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新背景设置
     */
    public void updateBackground(String backgroundImage, String backgroundColor) {
        this.backgroundImage = backgroundImage;
        this.backgroundColor = backgroundColor;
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
     * 是否已发布
     */
    public boolean isPublished() {
        return this.status == 2;
    }

    /**
     * 是否已下线
     */
    public boolean isOffline() {
        return this.status == 3;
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

    /**
     * 校验页面名称
     */
    private static void validatePageName(String pageName) {
        if (pageName == null || pageName.trim().isEmpty()) {
            throw new IllegalArgumentException("页面名称不能为空");
        }
        if (pageName.length() > 100) {
            throw new IllegalArgumentException("页面名称不能超过100个字符");
        }
    }

    /**
     * 校验页面编码
     */
    private static void validatePageCode(String pageCode) {
        if (pageCode == null || pageCode.trim().isEmpty()) {
            throw new IllegalArgumentException("页面编码不能为空");
        }
        if (pageCode.length() > 50) {
            throw new IllegalArgumentException("页面编码不能超过50个字符");
        }
        if (!pageCode.matches("^[a-zA-Z][a-zA-Z0-9_]*$")) {
            throw new IllegalArgumentException("页面编码必须以字母开头，只能包含字母、数字和下划线");
        }
    }
}
