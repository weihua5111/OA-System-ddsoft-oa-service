package org.flowengine.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Sync Message DTO
 *
 * @author 陈伟华
 */
@Data
public class SyncMessageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Message ID */
    private String id;

    /** Session ID */
    @NotBlank(message = "Session ID cannot be empty")
    private String sessionId;

    /** Chat type: friend/group */
    @NotBlank(message = "Chat type cannot be empty")
    private String chatType;

    /** Message type: TEXT/IMAGE/FILE */
    @NotBlank(message = "Message type cannot be empty")
    private String messageType;

    /** Message content */
    private String content;

    /** Receive type */
    private String receiveType;

    /** Source type: 1-normal/2-system/3-robot */
    private String sourceType;

    /** Sender user ID */
    @NotNull(message = "Sender ID cannot be null")
    private Long senderId;

    /** Sender name */
    private String senderName;

    /** Sender avatar */
    private String senderAvatar;

    /** Receiver user ID */
    private Long receiverId;

    /** Group ID */
    private String groupId;

    /** Encryption type: NORMAL/E2EE */
    private String encryptionType;

    /** Message status */
    private String messageStatus;

    /** Client message ID */
    private String clientMsgId;

    /** Device type */
    private String deviceType;

    /** Send time */
    private LocalDateTime sendTime;

    /** Create time */
    private LocalDateTime createTime;
}
