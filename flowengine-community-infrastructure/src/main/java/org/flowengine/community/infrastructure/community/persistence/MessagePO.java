package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 消息 PO - 对应表 fe_community_message
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_community_message")
public class MessagePO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 发送者用户ID
     */
    @TableField("from_user_id")
    private String fromUserId;

    /**
     * 接收者用户ID
     */
    @TableField("to_user_id")
    private String toUserId;

    /**
     * 消息内容
     */
    @TableField("content")
    private String content;

    /**
     * 是否已读：0-未读 1-已读
     */
    @TableField("is_read")
    private String isRead;

    /**
     * 消息类型
     */
    @TableField("message_type")
    private String messageType;
}
