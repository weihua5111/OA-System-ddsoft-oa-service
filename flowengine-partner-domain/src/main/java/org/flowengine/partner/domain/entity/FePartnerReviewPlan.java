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
 * 伙伴复审计划（契约 01 卷资源 reviewPlan，表 fe_partner_review_plan）。
 * 20261116-chenweihua：owner 档子资源 —— 归属借父伙伴 fe_partner 推导。P0 建表、本批次（P1）启用。
 *
 * <p>纯 POJO；对外字段以附录 A 的 reviewPlan 条目为准
 * （id/partnerId/reviewType/lastReviewDate/nextReviewDate/reviewer/status/result/score/notes）。
 * 日期 yyyy-MM-dd 用 String 承接；process_inst_id 是审批预留列（决策 D1：只预留不实现），不进对外 DTO。
 *
 * <p>status 以前端 ReviewStatus 为准：pending / in_progress / done / overdue（旧稿 doing 为笔误）。
 * 完成走 POST /partner/reviewPlan/complete（仅 in_progress 可完成、notes 必填、score 0~100，
 * 可选资质失效联动 expiredQualificationIds / revokedQualificationIds）。
 */
@Data
@Accessors(chain = true)
public class FePartnerReviewPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 复审类型：annual / quarterly / qualification / risk / kyb */
    private String reviewType;

    /** 上次复审日期 yyyy-MM-dd */
    private String lastReviewDate;

    /** 下次复审日期 yyyy-MM-dd（逾期判定依据） */
    private String nextReviewDate;

    /** 复审人姓名 */
    private String reviewer;

    /** review_plan_status 枚举：pending / in_progress / done / overdue */
    private String status;

    /** 复审结论：pass / conditional / fail */
    private String result;

    /** 复审得分 0~100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal score;

    /** 复审结论说明（完成时必填） */
    private String notes;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    /** 审批流程实例 id 预留（决策 D1：只预留不实现），内部列不暴露 */
    @JsonIgnore
    private String processInstId;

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