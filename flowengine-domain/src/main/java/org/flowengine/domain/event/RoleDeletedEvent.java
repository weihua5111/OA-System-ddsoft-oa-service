package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * 角色删除领域事件
 *
 * @author 陈伟华
 * @since 2026-04-11
 */
@Getter
public class RoleDeletedEvent extends DomainEvent {

    /** 角色名称 */
    private final String roleName;

    /** 角色标识 */
    private final String roleKey;

    /** 租户ID */
    private final String tenantId;

    /** 删除者 */
    private final String deletedBy;

    @Builder
    public RoleDeletedEvent(Object source, Long aggregateId, Long version,
            String roleName, String roleKey, String tenantId, String deletedBy) {
        super(source, "SysRole", String.valueOf(aggregateId), version, "RoleDeletedEvent");
        this.roleName = roleName;
        this.roleKey = roleKey;
        this.tenantId = tenantId;
        this.deletedBy = deletedBy;
    }

    @Override
    public String getEventType() { return "RoleDeletedEvent"; }

    @Override
    public String getEventDescription() { return "Role deleted: " + roleName; }
}
