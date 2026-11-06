package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 聊天会话响应 DTO（兼容前端 LayIM 格式）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatSessionDTO {
    private String id;
    /** 消息表 im_message.session_id，前端统一使用该字段查询与渲染聊天记录。 */
    private String sessionId;
    private String userId;
    private String userName;
    private String userPhoto;
    private String toUserId;
    private String toUserName;
    private String toUserPhoto;
    private String type;
    private String groupId;
    private LocalDateTime createTime;
    private LocalDateTime topingTime;
    private LocalDateTime lastChatTime;
    private boolean isTop;
    private int unRead;
    private boolean notDisturb;
    private String duration;
    private boolean isShow;
    private String lastMessageContent;
    private String lastMessageType;
    /**
     * 20261106-chenweihua：本会话未读@我条数（「有人@我」红点），与 unRead 独立。
     * 加在最后：本 DTO 有位置构造调用，追加在尾部把影响面限定在一处。
     */
    private int mentionUnread;
}
