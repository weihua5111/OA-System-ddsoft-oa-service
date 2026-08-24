package org.flowengine.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.AllArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Message Send DTO
 *
 * @author 陈伟华
 */
@Data
@AllArgsConstructor
public class MessageSendDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Session ID */
    @NotBlank(message = "Session ID cannot be empty")
    private String sessionId;

    /** Receiver user ID (for single chat) */
    private Long receiverId;

    /** Receiver user name */
    private String receiverName;

    /** Group ID (for group chat) */
    private String groupId;

    /** Message type: text/image/file/audio/video */
    @NotBlank(message = "Message type cannot be empty")
    private String messageType;

    /** Message content */
    @NotBlank(message = "Message content cannot be empty")
    private String content;

    /** Content format: plain/html/markdown */
    private String contentFormat = "plain";

    /** Reply message ID */
    private String replyMessageId;

    /** Reply message content */
    private String replyContent;

    /** Quote message ID */
    private String quoteMessageId;

    /** Quote message content */
    private String quoteContent;

    /** Attachment URLs (JSON array) */
    private List<String> attachments;

    /** Client message ID (unique identifier from client) */
    private String clientMsgId;

    /** Device type: web/mobile/pc */
    private String deviceType;

    /** IP address */
    private String ipAddress;

    /** Extended data (JSON format) */
    private String extData;
}
