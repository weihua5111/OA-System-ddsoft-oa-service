package org.flowengine.im.infrastructure.persistence.po;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P1-6: 消息收藏持久化对象（表 im_message_favorite）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImMessageFavoritePO {

    private String id;
    private String userId;
    private String msgId;
    private String sessionId;
    private String sessionType;
    private String sessionName;
    private String content;
    private String contentType;
    private String senderId;
    private String senderName;
    private String senderAvatar;
    private String remark;
    private LocalDateTime favoriteTime;
    private LocalDateTime createTime;
}
