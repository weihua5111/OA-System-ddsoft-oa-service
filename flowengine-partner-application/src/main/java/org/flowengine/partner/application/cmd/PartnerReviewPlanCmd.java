package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 伙伴复审计划新增/修改入参（契约 01 卷资源 reviewPlan 通用桥接）。
 * 20261116-chenweihua：通用 PUT 仅枚举校验、无状态机守卫（02 卷通用约定）；
 * pending→in_progress 无专用端点，只能走通用 PUT。完成走 POST /partner/reviewPlan/complete。
 * 日期 yyyy-MM-dd 字符串承接；partnerId 仅新建生效，修改不可迁移。
 */
@Data
public class PartnerReviewPlanCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long partnerId;

    /** 复审类型：annual / quarterly / qualification / risk / kyb */
    private String reviewType;

    /** 上次复审日期 yyyy-MM-dd */
    private String lastReviewDate;

    /** 下次复审日期 yyyy-MM-dd */
    private String nextReviewDate;

    /** 复审人姓名 */
    private String reviewer;

    /** review_plan_status 枚举：pending / in_progress / done / overdue */
    private String status;

    /** 复审结论：pass / conditional / fail */
    private String result;

    /** 复审得分 0~100 */
    private BigDecimal score;

    /** 复审结论说明 */
    private String notes;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}