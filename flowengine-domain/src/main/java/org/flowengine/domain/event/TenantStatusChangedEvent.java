package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * Tenant status changed domain event.
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
public class TenantStatusChangedEvent extends DomainEvent {

    private final String tenantCode;
    private final String oldStatus;
    private final String newStatus;
    private final String reason;
    private final String operator;

    @Builder
    public TenantStatusChangedEvent(Object source, Long aggregateId, Long version,
            String tenantCode, String oldStatus, String newStatus,
            String reason, String operator) {
        super(source, "SysTenant", String.valueOf(aggregateId), version, "TenantStatusChangedEvent");
        this.tenantCode = tenantCode;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.reason = reason;
        this.operator = operator;
    }

    @Override
    public String getEventType() { return "TenantStatusChangedEvent"; }

    @Override
    public String getEventDescription() { return "Tenant status changed: " + tenantCode; }
}
