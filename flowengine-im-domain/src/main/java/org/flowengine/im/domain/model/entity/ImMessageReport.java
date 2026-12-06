package org.flowengine.im.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM 消息举报记录实体。
 * <p>同一举报人对同一条消息只保留一条记录（表上有唯一约束），重复举报不会重复落库。
 * 20261206-chenweihua
 */
@Data
@TableName("im_message_report")
public class ImMessageReport {

    /** 处理状态：待处理 */
    public static final int STATUS_PENDING = 0;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 被举报消息ID（im_message.msg_id） */
    private String msgId;

    /** 消息所属会话ID */
    private String sessionId;

    /** 举报人用户ID */
    private String reporterId;

    /** 被举报消息的发送人用户ID */
    private String targetUserId;

    /** 举报原因（枚举码，文案由前端渲染） */
    private String reason;

    /** 补充说明 */
    private String description;

    /** 处理状态：0-待处理 1-已处理 2-已驳回 */
    private Integer status;

    /** 举报时间 */
    private LocalDateTime createTime;

    /** 租户编号 */
    private String tenantId;
}
