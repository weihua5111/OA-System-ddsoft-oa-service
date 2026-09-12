package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 会话读游标持久化对象
 * 
 * @author ChenWeihua
 * @date 2026-09-12
 */
@Getter
@Setter
@TableName("im_conversation_read_cursor")
public class ImConversationReadCursorPO {

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    @TableField("user_id")
    private Long userId;

    private String sessionId;

    @TableField("conversation_seq")
    private Long conversationSeq;

    private String msgId;

    @TableField("last_read_time")
    private LocalDateTime lastReadTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
