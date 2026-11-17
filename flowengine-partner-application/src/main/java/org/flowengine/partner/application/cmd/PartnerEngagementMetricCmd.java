package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 伙伴参与度指标新增/修改入参（契约 01 卷 §1.3 engagementMetric 通用桥接）。
 * 20261116-chenweihua：activeScore / level 是可编辑字段（PvEngagementTable 表单显式传值）：
 * create 未传 activeScore 按种子公式计算、未传 level 按 engagementLevelOf 计算；
 * 显式 activeScore 校验 0~100；update 不强制重算（忠实 demo saveEngagement 的 Object.assign）。
 * partnerId 仅新建生效，修改不可迁移。
 */
@Data
public class PartnerEngagementMetricCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long partnerId;

    /** 统计期间（如 2026-Q3；每伙伴每期间至多一条） */
    private String period;

    /** 登录天数 */
    private Integer loginDays;

    /** 档案完整度 0~100 */
    private BigDecimal profileCompleteness;

    /** 培训完成度 0~100 */
    private BigDecimal trainingCompletion;

    /** 资产下载次数 */
    private Integer assetDownload;

    /** 平均响应时长（小时） */
    private BigDecimal responseHours;

    /** 参与度总分 0~100（可编辑；create 缺省按种子公式计算） */
    private BigDecimal activeScore;

    /** 健康度等级：excellent / good / watch / risk（可编辑；create 缺省按阈值计算） */
    private String level;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}