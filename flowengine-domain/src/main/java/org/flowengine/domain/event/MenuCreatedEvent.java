package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * Menu created domain event.
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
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

    @Builder
    public MenuCreatedEvent(Object source, Long aggregateId, Long version,
            String menuName, Long parentId, Integer orderNum, String path,
            String component, String menuType, Boolean visible, Boolean isCache,
            String perms, String icon, String tenantId, String createdBy) {
        super(source, "SysMenu", String.valueOf(aggregateId), version, "MenuCreatedEvent");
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

    @Override
    public String getEventType() { return "MenuCreatedEvent"; }

    @Override
    public String getEventDescription() { return "Menu created: " + menuName; }
}
