package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * 部门删除领域事件
 *
 * @author 陈伟华
 * @since 2026-04-11
 */
@Getter
public class DeptDeletedEvent extends DomainEvent {

    /** 部门名称 */
    private final String deptName;

    /** 租户ID */
    private final String tenantId;

    /** 删除者 */
    private final String deletedBy;

    @Builder
    public DeptDeletedEvent(Object source, Long aggregateId, Long version,
            String deptName, String tenantId, String deletedBy) {
        super(source, "SysDept", String.valueOf(aggregateId), version, "DeptDeletedEvent");
        this.deptName = deptName;
        this.tenantId = tenantId;
        this.deletedBy = deletedBy;
    }

    @Override
    public String getEventType() { return "DeptDeletedEvent"; }

    @Override
    public String getEventDescription() { return "Dept deleted: " + deptName; }
}
