package org.flowengine.domain.event;

import lombok.Builder;
import lombok.Getter;

/**
 * 用户创建事件
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Getter
public class UserCreatedEvent extends DomainEvent {

    private final String userName;
    private final String nickName;
    private final String email;
    private final String phonenumber;
    private final Long deptId;
    private final String tenantId;
    private final String userType;
    private final String createdBy;

    @Builder
    public UserCreatedEvent(Object source, Long aggregateId, Long version,
            String userName, String nickName, String email, String phonenumber,
            Long deptId, String tenantId, String userType, String createdBy) {
        super(source, "SysUser", String.valueOf(aggregateId), version, "UserCreatedEvent");
        this.userName = userName;
        this.nickName = nickName;
        this.email = email;
        this.phonenumber = phonenumber;
        this.deptId = deptId;
        this.tenantId = tenantId;
        this.userType = userType;
        this.createdBy = createdBy;
    }

    @Override
    public String getEventType() { return "UserCreatedEvent"; }

    @Override
    public String getEventDescription() { return "User created: " + userName; }
}
