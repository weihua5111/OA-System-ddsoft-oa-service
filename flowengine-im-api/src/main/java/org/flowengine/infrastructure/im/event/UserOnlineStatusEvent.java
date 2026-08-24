package org.flowengine.infrastructure.im.event;

import lombok.Getter;

/**
 * 用户在线状态变更事件
 * 用于解耦 SSE 和 WebSocket 的状态通知
 * 
 * 20260526-新增
 */
@Getter
public class UserOnlineStatusEvent {

    private final String userId;
    private final String status; // "online" or "offline"

    public UserOnlineStatusEvent(String userId, String status) {
        this.userId = userId;
        this.status = status;
    }
}
