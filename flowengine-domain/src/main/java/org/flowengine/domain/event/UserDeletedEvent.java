package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * 用户删除事件
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
public class UserDeletedEvent extends DomainEvent {

    private final String userName;
    private final String tenantId;
    private final String deleteBy;

    @Builder
    public UserDeletedEvent(Object source, Long aggregateId, Long version,
            String userName, String tenantId, String deleteBy) {
        super(source, "SysUser", String.valueOf(aggregateId), version, "UserDeletedEvent");
        this.userName = userName;
        this.tenantId = tenantId;
        this.deleteBy = deleteBy;
    }

    @Override
    public String getEventType() { return "UserDeletedEvent"; }

    @Override
    public String getEventDescription() { return "User deleted: " + userName; }
}
