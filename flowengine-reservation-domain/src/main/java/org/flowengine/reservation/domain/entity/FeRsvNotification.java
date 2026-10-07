package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 通知发送记录。
 * 20261007-chenweihua：复用系统既有通知通道（站内信/邮件/IM），本表只做发送留痕与失败重试，
 * 不新建通道体系。用户问「我为什么没收到提醒」时，运营要能查到这一条到底发出去没有、
 * 失败原因是什么；只发不留痕的话这类问题永远无法回答。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_notification")
public class FeRsvNotification implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;
    private Long ruleId;

    /** site 站内信 / sms 短信 / email 邮件 / im 企业 IM */
    private String channel;

    private String receiver;
    private String contentRendered;

    /** pending 待发 / sent 已发 / failed 失败 */
    private String sendStatus;

    private LocalDateTime sendTime;
    private String failReason;
    private Integer retryCount;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
