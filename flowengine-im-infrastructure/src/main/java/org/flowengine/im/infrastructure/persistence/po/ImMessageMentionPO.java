package org.flowengine.im.infrastructure.persistence.po;


import org.flowengine.im.domain.model.row.ImMessageMention;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * IM 消息@提及明细（表 im_message_mention，每人一行）。
 * <p>
 * 之所以独立成表而不是塞进 im_message.ext_data：@我列表与「有人@我」徽标都是
 * 按 (user_id, is_read) 的高频条件查询，JSON 列走不了索引。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImMessageMentionPO implements ImMessageMention {
    private String id;
    private String messageId;
    /** 群聊 = groupId，与 im_message.session_id 口径一致 */
    private String sessionId;
    private String groupId;
    private String chatType;
    /** 被提及者 */
    private Long userId;
    private Long fromUserId;
    private String fromUserName;
    /** USER=@某人，ALL=@所有人 */
    private String mentionType;
    private String isRead;
    private LocalDateTime readTime;
    private LocalDateTime createTime;
}
