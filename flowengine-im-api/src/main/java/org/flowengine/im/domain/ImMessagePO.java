package org.flowengine.im.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM消息实体类
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("im_message")
public class ImMessagePO extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String sessionId;

    private String messageType;

    private String content;

    private String contentFormat;

    private Long senderId;

    private String senderName;

    private String senderAvatar;

    private Long receiverId;

    private String receiverName;

    private String groupId;

    private String replyMessageId;

    private String replyContent;

    private String quoteMessageId;

    private String quoteContent;

    private String messageStatus;

    private String isRead;

    private LocalDateTime readTime;

    private LocalDateTime recallTime;

    private Long recallBy;

    private String attachments;

    private String extData;

    private String deviceType;

    private String ipAddress;

    private String clientMsgId;

    private LocalDateTime sendTime;

    @TableLogic
    private String delFlag;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private String remark;
}
