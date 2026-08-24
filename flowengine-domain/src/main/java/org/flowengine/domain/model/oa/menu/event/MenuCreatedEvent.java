package org.flowengine.domain.model.oa.menu.event;

import org.flowengine.domain.event.DomainEvent;

/**
 * Menu created domain event.
 */
public class MenuCreatedEvent extends DomainEvent {

    private final String menuName;
    private final Long parentId;
    private final Integer orderNum;
    private final String path;
    private final String component;
    private final String menuType;
    private final Boolean visible;
    private final Boolean isCache;
    private final String perms;
    private final String icon;
    private final String tenantId;
    private final String createdBy;

    public MenuCreatedEvent(Object source, Long aggregateId, Long version,
            String menuName, Long parentId, Integer orderNum, String path,
            String component, String menuType, Boolean visible, Boolean isCache,
            String perms, String icon, String tenantId, String createdBy) {
        super(source, "OaMenu", String.valueOf(aggregateId), version, "MenuCreatedEvent");
        this.menuName = menuName;
        this.parentId = parentId;
        this.orderNum = orderNum;
        this.path = path;
        this.component = component;
        this.menuType = menuType;
        this.visible = visible;
        this.isCache = isCache;
        this.perms = perms;
        this.icon = icon;
        this.tenantId = tenantId;
        this.createdBy = createdBy;
    }

    @Override public String getEventType() { return "MenuCreated"; }
    @Override public String getEventDescription() { return "Menu created: " + menuName; }

    public String getMenuName() { return menuName; }
    public Long getParentId() { return parentId; }
    public Integer getOrderNum() { return orderNum; }
    public String getPath() { return path; }
    public String getComponent() { return component; }
    public String getMenuType() { return menuType; }
    public Boolean getVisible() { return visible; }
    public Boolean getIsCache() { return isCache; }
    public String getPerms() { return perms; }
    public String getIcon() { return icon; }
    public String getTenantId() { return tenantId; }
    public String getCreatedBy() { return createdBy; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private Object source;
        private Long aggregateId;
        private Long version;
        private String menuName;
        private Long parentId;
        private Integer orderNum;
        private String path;
        private String component;
        private String menuType;
        private Boolean visible;
        private Boolean isCache;
        private String perms;
        private String icon;
        private String tenantId;
        private String createdBy;

        public Builder source(Object source) { this.source = source; return this; }
        public Builder aggregateId(Long aggregateId) { this.aggregateId = aggregateId; return this; }
        public Builder version(Long version) { this.version = version; return this; }
        public Builder menuName(String menuName) { this.menuName = menuName; return this; }
        public Builder parentId(Long parentId) { this.parentId = parentId; return this; }
        public Builder orderNum(Integer orderNum) { this.orderNum = orderNum; return this; }
        public Builder path(String path) { this.path = path; return this; }
        public Builder component(String component) { this.component = component; return this; }
        public Builder menuType(String menuType) { this.menuType = menuType; return this; }
        public Builder visible(Boolean visible) { this.visible = visible; return this; }
        public Builder isCache(Boolean isCache) { this.isCache = isCache; return this; }
        public Builder perms(String perms) { this.perms = perms; return this; }
        public Builder icon(String icon) { this.icon = icon; return this; }
        public Builder tenantId(String tenantId) { this.tenantId = tenantId; return this; }
        public Builder createdBy(String createdBy) { this.createdBy = createdBy; return this; }

        public MenuCreatedEvent build() {
            return new MenuCreatedEvent(source, aggregateId, version, menuName, parentId,
                orderNum, path, component, menuType, visible, isCache, perms, icon, tenantId, createdBy);
        }
    }
}

