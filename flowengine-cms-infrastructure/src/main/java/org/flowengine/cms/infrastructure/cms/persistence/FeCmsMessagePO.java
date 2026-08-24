package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * CMS消息推送持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_message")
public class FeCmsMessagePO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 消息类型 */
    private String messageType;

    /** 消息标题 */
    private String title;

    /** 消息内容 */
    private String content;

    /** 接收人ID */
    private Long receiverId;

    /** 接收人名称 */
    private String receiverName;

    /** 是否已读: 0-未读 1-已读 */
    private String isRead;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 阅读时间 */
    private LocalDateTime readTime;

    /** 删除标记 */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}