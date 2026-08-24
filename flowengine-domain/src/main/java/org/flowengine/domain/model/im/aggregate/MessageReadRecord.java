package org.flowengine.domain.model.im.aggregate;

import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 消息阅读记录聚合根
 * 记录消息的阅读情况
 *
 * @author ChenWeihua
 */
@Getter
public class MessageReadRecord {

    private String id;
    private String msgId;
    private String userId;
    private String userName;
    private String userAvatar;
    private LocalDateTime readTime;

    public MessageReadRecord() {
        this.readTime = LocalDateTime.now();
    }

    public static MessageReadRecord create(String id, String msgId, String userId,
                                           String userName, String userAvatar) {
        MessageReadRecord record = new MessageReadRecord();
        record.id = id;
        record.msgId = msgId;
        record.userId = userId;
        record.userName = userName;
        record.userAvatar = userAvatar;
        return record;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setMsgId(String msgId) {
        this.msgId = msgId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public void setUserAvatar(String userAvatar) {
        this.userAvatar = userAvatar;
    }

    public void setReadTime(LocalDateTime readTime) {
        this.readTime = readTime;
    }
}
