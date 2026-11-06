package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 即时通讯消息持久化对象
 * <p>
 * 对应数据库表 im_message。
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Getter
@Setter
@TableName("im_message")
public class ImMessagePO {

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    private String sessionId;

    /** P1-10新增：客户端消息ID，用于幂等性校验 */
    @TableField("client_msg_id")
    private String clientMsgId;

    /** P2-17新增：会话级序列号，用于保证消息顺序和缺口检测 */
    @TableField("conversation_seq")
    private Long conversationSeq;

    /** 数据库当前为 bigint，仅保存系统内部数字用户 ID；外部字符串 ID 通过 session_id 保留会话归属。 */
    @TableField("from_user_id")
    private Long fromUserId;

    @TableField("from_user_name")
    private String fromUserName;

    /** 数据库当前为 bigint，仅保存系统内部数字用户 ID；外部字符串 ID 通过 session_id 保留会话归属。 */
    @TableField("to_user_id")
    private Long toUserId;

    @TableField("to_user_name")
    private String toUserName;

    @TableField("chat_type")
    private String chatType;

    @TableField("message_type")
    private String messageType;

    private String content;

    @TableField("content_type")
    private String contentType;

    @TableField("ext_data")
    private String extData;

    @TableField("send_time")
    private LocalDateTime sendTime;

    @TableField("is_read")
    private String readStatus;

    @TableField("recall_days")
    private Integer recallDays;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    /** P0-1新增：撤回时间 - 消息被撤回的时间戳 */
    @TableField("withdraw_time")
    private LocalDateTime withdrawTime;

    /** P0-1新增：撤回操作人ID - 执行撤回操作的用户ID */
    @TableField("withdraw_user_id")
    private Long withdrawUserId;

    /** P0-1新增：撤回原因 - 撤回时的原因说明（可选） */
    @TableField("withdraw_reason")
    private String withdrawReason;

    /** P0-1新增：已读人数 - 该消息已被多少人已读 */
    @TableField("read_count")
    private Integer readCount;

    /** P0-1新增：已读用户ID列表 - JSON数组格式，如 "[1,2,3]" */
    @TableField("read_user_ids")
    private String readUserIds;

    /** P0-1新增：最后已读时间 - 该消息最后一次被已读的时间 */
    @TableField("last_read_time")
    private LocalDateTime lastReadTime;

    /** 20261106-chenweihua：被@用户ID，逗号分隔；仅群聊有值 */
    @TableField("at_user_ids")
    private String atUserIds;

    /** 20261106-chenweihua：1=@所有人（仅群主/管理员可用） */
    @TableField("at_all")
    private Integer atAll;
}
