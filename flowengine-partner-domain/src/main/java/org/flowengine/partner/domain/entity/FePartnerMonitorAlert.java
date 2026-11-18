package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 持续监控告警（契约 05 卷 §5.7 专项族 audit，表 fe_partner_monitor_alert）。
 * 20261116-chenweihua：系统/KYB 联动派生，契约无 create 端点，不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.16 为准
 * （id/partnerId/source/level/title/detail/status/triggeredAt/handler/resolveNote/resolvedAt）。
 * triggeredAt/resolvedAt 日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>open 待处理 →（acknowledge）acknowledged 已认领 →（resolve）resolved 已解除；
 * open/acknowledged 均可直接 resolve。已解除不可重复处理。
 */
@Data
@Accessors(chain = true)
public class FePartnerMonitorAlert implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴主档 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** alert_source：kyb/financial/quality/delivery/compliance */
    private String source;

    /** alert_level：high/medium/low */
    private String level;

    /** 告警标题 */
    private String title;

    /** 告警详情 */
    private String detail;

    /** alert_status：open/acknowledged/resolved */
    private String status;

    /** 触发日期 yyyy-MM-dd */
    private String triggeredAt;

    /** 认领/处理人 */
    private String handler;

    /** 解除说明（解除必填） */
    private String resolveNote;

    /** 解除日期 yyyy-MM-dd */
    private String resolvedAt;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}