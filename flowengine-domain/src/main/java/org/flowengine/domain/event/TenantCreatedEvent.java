package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * Tenant created domain event.
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
public class TenantCreatedEvent extends DomainEvent {

    private final String tenantCode;
    private final String tenantName;
    private final String contactName;
    private final String contactPhone;
    private final String contactEmail;

    @Builder
    public TenantCreatedEvent(Object source, Long aggregateId, Long version,
            String tenantCode, String tenantName, String contactName,
            String contactPhone, String contactEmail) {
        super(source, "SysTenant", String.valueOf(aggregateId), version, "TenantCreatedEvent");
        this.tenantCode = tenantCode;
        this.tenantName = tenantName;
        this.contactName = contactName;
        this.contactPhone = contactPhone;
        this.contactEmail = contactEmail;
    }

    @Override
    public String getEventType() { return "TenantCreatedEvent"; }

    @Override
    public String getEventDescription() { return "Tenant created: " + tenantName; }
}
