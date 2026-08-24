package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * Dept created domain event.
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
public class DeptCreatedEvent extends DomainEvent {

    private final String deptName;
    private final Long parentId;
    private final String ancestors;
    private final Integer deptSort;
    private final String leader;
    private final String phone;
    private final String email;
    private final String tenantId;
    private final String createdBy;

    @Builder
    public DeptCreatedEvent(Object source, Long aggregateId, Long version,
            String deptName, Long parentId, String ancestors, Integer deptSort,
            String leader, String phone, String email, String tenantId, String createdBy) {
        super(source, "SysDept", String.valueOf(aggregateId), version, "DeptCreatedEvent");
        this.deptName = deptName;
        this.parentId = parentId;
        this.ancestors = ancestors;
        this.deptSort = deptSort;
        this.leader = leader;
        this.phone = phone;
        this.email = email;
        this.tenantId = tenantId;
        this.createdBy = createdBy;
    }

    @Override
    public String getEventType() { return "DeptCreatedEvent"; }

    @Override
    public String getEventDescription() { return "Dept created: " + deptName; }
}
