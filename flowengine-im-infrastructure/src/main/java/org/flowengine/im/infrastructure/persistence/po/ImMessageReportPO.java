package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM 消息举报记录持久化对象（M4 im I1 批：字段与注解逐字承接纯化前 {@code ImMessageReport} 实体）。
 */
@Data
@TableName("im_message_report")
public class ImMessageReportPO {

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
