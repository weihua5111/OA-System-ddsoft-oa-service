package org.flowengine.im.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Session DTO
 *
 * @author 陈伟华
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SessionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Session ID */
    private String id;

    /** Session type: single/group */
    private String sessionType;

    /** Session name */
    private String sessionName;

    /** Session avatar */
    private String avatar;

    /** Owner user ID */
    private Long ownerId;

    /** Target user ID */
    private Long targetUserId;

    /** Target user name */
    private String targetUserName;

    /** Target user avatar */
    private String targetUserAvatar;

    /** Group ID */
    private String groupId;

    /** Last message ID */
    private String lastMessageId;

    /** Last message content */
    private String lastMessageContent;

    /** Last message type */
    private String lastMessageType;

    /** Last message time */
    private LocalDateTime lastMessageTime;

    /** Unread count */
    private Integer unreadCount;

    /** Is pinned: 0-no/1-yes */
    private String isTop;

    /** Is muted: 0-no/1-yes */
    private String isMuted;

    /** Session status: 0-normal/1-closed */
    private String status;

    /** Extended data */
    private String extData;

    /** Create time */
    private LocalDateTime createTime;

    /** Update time */
    private LocalDateTime updateTime;
}
