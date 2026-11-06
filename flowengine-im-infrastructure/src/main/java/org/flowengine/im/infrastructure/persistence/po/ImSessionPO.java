package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM会话持久化对象
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
@Data
@EqualsAndHashCode
@TableName("im_session")
public class ImSessionPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String sessionType;
    private String sessionName;
    private String avatar;
    private Long ownerId;
    /** 目标用户 ID，兼容数字用户 ID 与企业微信/外部系统字符串 ID */
    private String targetUserId;
    private String groupId;
    private String lastMessageId;
    private String lastMessageContent;
    private String lastMessageType;
    private LocalDateTime lastMessageTime;
    private Integer unreadCount;
    /** 20261106-chenweihua：@提及未读条数，与 unreadCount 语义独立 */
    private Integer mentionUnread;
    /** 20261106-chenweihua：按用户「清空聊天记录」的水印，读取消息时用它过滤，null=从未清空 */
    private LocalDateTime clearTime;
    private String isTop;
    private String isMuted;
    private String status;
    private String extData;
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
