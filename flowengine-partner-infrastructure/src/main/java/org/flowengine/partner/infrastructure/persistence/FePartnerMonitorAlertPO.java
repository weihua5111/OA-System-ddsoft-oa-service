package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 持续监控告警持久化对象（fe_partner_monitor_alert，迁移 47）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * triggered_at/resolved_at 是 date 列（demo 日期粒度），用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_monitor_alert")
public class FePartnerMonitorAlertPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String source;

    private String level;

    private String title;

    private String detail;

    private String status;

    private LocalDate triggeredAt;

    private String handler;

    private String resolveNote;

    private LocalDate resolvedAt;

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