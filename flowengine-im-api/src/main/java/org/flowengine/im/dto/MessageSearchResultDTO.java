package org.flowengine.im.dto;
import lombok.Data;

@Data
public class MessageSearchResultDTO {
    private String msgId;
    private String sessionId;
    private String sessionType;
    private String fromUserId;
    private String fromUserName;
    private String toUserId;
    private String toUserName;
    private String content;
    private String contentType;
    private Object createTime;
    private String highlighted;
    private String avatar;
    private String nickName;

    public MessageSearchResultDTO() {}

    public MessageSearchResultDTO(String msgId, String sessionId, String sessionType,
            String fromUserId, String fromUserName, String toUserId, String toUserName,
            String content, String contentType, Object createTime, String highlighted,
            String avatar, String nickName) {
        this.msgId = msgId;
        this.sessionId = sessionId;
        this.sessionType = sessionType;
        this.fromUserId = fromUserId;
        this.fromUserName = fromUserName;
        this.toUserId = toUserId;
        this.toUserName = toUserName;
        this.content = content;
        this.contentType = contentType;
        this.createTime = createTime;
        this.highlighted = highlighted;
        this.avatar = avatar;
        this.nickName = nickName;
    }
}
