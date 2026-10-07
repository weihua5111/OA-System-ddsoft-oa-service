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
 * 通知模板。
 * 20261007-chenweihua：对应 fe_rsv_notify_tpl，一个事件（event_key）在不同渠道各配一条。
 *
 * <p><b>只落配置，不碰发送基础设施</b>：本表定义"什么事件、什么渠道、提前多久、发什么文案"，
 * 实际发送复用项目既有的短信/邮件/站内信通道，发送记录落 fe_rsv_notification。
 * 预约域不新建发送通道，避免与系统既有通知能力重复建设。
 *
 * <p><b>offset_min 的符号约定</b>：负数表示事件发生前（提前 -30 分钟提醒），
 * 正数表示事件发生后（发生后 120 分钟追问未响应）。
 * 用带符号整数而非两个字段，避免出现"提前量和延后量同时有值"的矛盾配置。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_notify_tpl")
public class FeRsvNotifyTpl implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属服务 ID；为空表示全局模板（对所有服务生效），便于沉淀通用提醒 */
    private Long serviceId;

    /**
     * 事件键：如 booking_success / booking_remind / noshow_warn / dispatch_timeout。
     * 稳定的事件键是消息与业务解耦的关键——改业务代码时不必同步改文案，
     * 反之新增一条提醒模板也不必发版。
     */
    private String eventKey;

    /** 渠道：site 站内信 / sms 短信 / email 邮件 / wechat 微信 */
    private String channel;

    /** 标题模板，支持 ${var} 占位符 */
    private String titleTpl;

    /** 正文模板，支持 ${var} 占位符 */
    private String contentTpl;

    /**
     * 偏移分钟数：负数=事件前（提前），正数=事件后（延后），0=事件当时。
     * 见类注释的符号约定。
     */
    private Integer offsetMin;

    /** 是否启用 */
    private String enabled;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
