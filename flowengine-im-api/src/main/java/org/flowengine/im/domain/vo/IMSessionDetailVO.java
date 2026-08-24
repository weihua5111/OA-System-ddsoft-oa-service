package org.flowengine.im.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM会话详情VO
 *
 * @author 陈伟华
 */
@Data
public class IMSessionDetailVO {

    private Long id;

    private Long userId;

    private Long targetId;

    private String targetName;

    private String targetAvatar;

    private String type;

    private String lastMessageId;

    private String lastMessageContent;

    private LocalDateTime lastMessageTime;

    private Integer unreadCount;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
