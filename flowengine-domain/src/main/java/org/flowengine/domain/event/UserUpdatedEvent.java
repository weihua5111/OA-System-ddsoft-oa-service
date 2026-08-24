package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * 用户更新事件
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
public class UserUpdatedEvent extends DomainEvent {

    private final String userName;
    private final String nickName;
    private final Long deptId;
    private final String tenantId;
    private final String updateBy;

    @Builder
    public UserUpdatedEvent(Object source, Long aggregateId, Long version,
            String userName, String nickName, Long deptId, String tenantId, String updateBy) {
        super(source, "SysUser", String.valueOf(aggregateId), version, "UserUpdatedEvent");
        this.userName = userName;
        this.nickName = nickName;
        this.deptId = deptId;
        this.tenantId = tenantId;
        this.updateBy = updateBy;
    }

    @Override
    public String getEventType() { return "UserUpdatedEvent"; }

    @Override
    public String getEventDescription() { return "User updated: " + userName; }
}
