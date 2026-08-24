package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 订阅通知记录持久化对象 - 对应 fe_wf_subscribe_notify 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_subscribe_notify")
public class WfSubscribeNotifyPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 通知ID */
    private String notifyId;

    /** 订阅ID */
    private String subscribeId;

    /** 流程实例ID */
    private String instId;

    /** 事件类型: START-发起, APPROVE-核准, REJECT-驳回, COMPLETE-完成, COMMENT-评论 */
    private String eventType;

    /** 通知接收用户ID */
    private String userId;

    /** 通知接收用户昵称 */
    private String userName;

    /** 通知标题 */
    private String title;

    /** 通知内容 */
    private String content;

    /** 通知方式: IN_APP-站内信, SMS-短信, EMAIL-邮件 */
    private String notifyType;

    /** 发送状态: PENDING-待发送, SENT-已发送, FAILED-发送失败 */
    private String sendStatus;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 阅读状态: UNREAD-未读, READ-已读 */
    private String readStatus;

    /** 阅读时间 */
    private LocalDateTime readTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private Long tenantId;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
