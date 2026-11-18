package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 伙伴参与度指标（契约 01 卷资源 engagementMetric，表 fe_partner_engagement_metric）。
 * 20261116-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。
 * 本资源是 GET /partner/info/health 健康度行的键（demo buildHealthRows 逐字：gdb.engagement.map）。
 *
 * <p>纯 POJO；对外字段以附录 A.17 为准
 * （id/partnerId/period/loginDays/profileCompleteness/trainingCompletion/assetDownload/
 * responseHours/activeScore/level）。
 *
 * <p><b>activeScore / level 是可编辑字段</b>（PvEngagementTable 表单显式传值）：
 * create 缺省时后端按种子公式算 activeScore、engagementLevelOf 算 level（阈值 80/62/45）；
 * update 不强制重算（忠实 demo saveEngagement 的 Object.assign）。
 * 每伙伴每期间至多一条（部分唯一索引 uk_partner_engagement_period）。
 */
@Data
@Accessors(chain = true)
public class FePartnerEngagementMetric implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 统计期间（如 2026-Q3） */
    private String period;

    /** 登录天数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer loginDays;

    /** 档案完整度（0-100） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal profileCompleteness;

    /** 培训完成度（0-100） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal trainingCompletion;

    /** 资产下载次数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer assetDownload;

    /** 平均响应时长（小时） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal responseHours;

    /** 参与度总分 0-100（可编辑；create 缺省按种子公式计算） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal activeScore;

    /** 健康度等级：excellent / good / watch / risk（阈值 80/62/45，可编辑） */
    private String level;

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
