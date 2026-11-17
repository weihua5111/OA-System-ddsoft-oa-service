package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 服务工单持久化对象（fe_partner_service_ticket，迁移 40）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 *
 * <p><b>kb_ids/satisfaction 是 text 列</b>（契约 00 卷 §4：JSON 一律 text）——
 * 纯 String 承接，不挂任何 TypeHandler，JSON 文本原样落库。
 *
 * <p><b>created_at/responded_at/resolved_at/closed_at 是 timestamp 列</b>（业务时间戳，
 * 精确到分钟），用 LocalDateTime 落库（未发生为 NULL）；对外 yyyy-MM-dd HH:mm 文本，
 * Converter 显式转换。demo 字段 desc 是 SQL 保留字 ⇒ 列名 ticket_desc、字段 ticketDesc。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_service_ticket")
public class FePartnerServiceTicketPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String ticketNo;

    private Long partnerId;

    private String category;

    private String priority;

    private String title;

    /** 问题描述（demo 字段 desc，SQL 保留字改列名） */
    private String ticketDesc;

    private String status;

    /** 工单创建时刻（业务字段，SLA 计时起点） */
    private LocalDateTime createdAt;

    /**
     * 可空业务列统一 updateStrategy=ALWAYS：服务层一律「加载全量 → 改字段 → 整体写回」，
     * 而全局 updateStrategy=NOT_NULL 会省略 null 列——reopen 要清空 resolvedAt/closedAt，
     * 不标 ALWAYS 会静默失效（crm FeCrmSmsTaskPO 同口径）。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String assignee;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime respondedAt;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime resolvedAt;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime closedAt;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String resolution;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reopenNote;

    /** 引用知识条目 id 数组 JSON */
    private String kbIds;

    /** 满意度回访 JSON {score,comment,at}；未评价为 NULL */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String satisfaction;

    private String remark;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}