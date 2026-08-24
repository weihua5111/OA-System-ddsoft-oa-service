package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * Role created domain event.
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
public class RoleCreatedEvent extends DomainEvent {

    private final String roleName;
    private final String roleKey;
    private final Integer roleSort;
    private final String dataScope;
    private final String tenantId;
    private final Long[] menuIds;
    private final String createdBy;

    @Builder
    public RoleCreatedEvent(Object source, Long aggregateId, Long version,
            String roleName, String roleKey, Integer roleSort,
            String dataScope, String tenantId, Long[] menuIds, String createdBy) {
        super(source, "SysRole", String.valueOf(aggregateId), version, "RoleCreatedEvent");
        this.roleName = roleName;
        this.roleKey = roleKey;
        this.roleSort = roleSort;
        this.dataScope = dataScope;
        this.tenantId = tenantId;
        this.menuIds = menuIds;
        this.createdBy = createdBy;
    }

    @Override
    public String getEventType() { return "RoleCreatedEvent"; }

    @Override
    public String getEventDescription() { return "Role created: " + roleName; }
}
