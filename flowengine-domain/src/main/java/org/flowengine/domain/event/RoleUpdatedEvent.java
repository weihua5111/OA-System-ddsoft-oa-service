package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * 角色更新领域事件
 *
 * @author 陈伟华
 * @since 2026-04-11
 */
@Getter
public class RoleUpdatedEvent extends DomainEvent {

    /** 角色名称 */
    private final String roleName;

    /** 角色标识 */
    private final String roleKey;

    /** 角色状态 */
    private final String status;

    /** 角色分类 */
    private final String roleCategory;

    /** 排序号 */
    private final Integer roleSort;

    /** 租户ID */
    private final String tenantId;

    /** 更新者 */
    private final String updatedBy;

    @Builder
    public RoleUpdatedEvent(Object source, Long aggregateId, Long version,
            String roleName, String roleKey, String status,
            String roleCategory, Integer roleSort,
            String tenantId, String updatedBy) {
        super(source, "SysRole", String.valueOf(aggregateId), version, "RoleUpdatedEvent");
        this.roleName = roleName;
        this.roleKey = roleKey;
        this.status = status;
        this.roleCategory = roleCategory;
        this.roleSort = roleSort;
        this.tenantId = tenantId;
        this.updatedBy = updatedBy;
    }

    @Override
    public String getEventType() { return "RoleUpdatedEvent"; }

    @Override
    public String getEventDescription() { return "Role updated: " + roleName; }
}
