package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 消息收藏 DTO
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageFavoriteDTO {
    private String id;
    private String userId;
    private String msgId;
    private String content;
    private String contentType;
    private String sessionId;
    /** friend / group */
    private String sessionType;
    private String sessionName;
    private String senderId;
    private String senderName;
    private String senderAvatar;
    private LocalDateTime createTime;
}
