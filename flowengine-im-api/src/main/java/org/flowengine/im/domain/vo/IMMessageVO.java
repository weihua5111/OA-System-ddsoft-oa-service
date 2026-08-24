package org.flowengine.im.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM消息VO
 *
 * @author 陈伟华
 */
@Data
public class IMMessageVO {

    private Long id;

    private Long sessionId;

    private Long senderId;

    private String senderName;

    private String senderAvatar;

    private Long receiverId;

    private String receiverName;

    private String content;

    private String contentType;

    private String messageType;

    private Boolean isRecall;

    private LocalDateTime recallTime;

    private LocalDateTime createTime;
}
