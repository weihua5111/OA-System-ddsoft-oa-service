package org.flowengine.im.domain.vo;

import lombok.Data;

/**
 * IM消息发送VO
 *
 * @author 陈伟华
 */
@Data
public class IMMessageSendVO {

    private String sessionId;

    private Long senderId;

    private String senderName;

    private String senderAvatar;

    private Long receiverId;

    private String content;

    private String contentType;

    private String messageType;
}
