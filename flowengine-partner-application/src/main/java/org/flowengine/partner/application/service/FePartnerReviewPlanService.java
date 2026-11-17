package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerReviewCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerReviewPlanCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.query.FePartnerReviewPlanQuery;

import java.util.List;

/**
 * 伙伴复审计划应用服务接口（契约 01 卷资源 reviewPlan，owner 档子资源）。
 * 20261116-chenweihua：通用 CRUD（PUT 仅枚举校验、无状态机守卫）+ 复审完成动作
 * （仅 in_progress 可完成、notes 必填、score 0~100、可选资质失效联动）。
 */
public interface FePartnerReviewPlanService {

    /** 分页列表（scope 经父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerReviewPlan> page(int pageNum, int pageSize, FePartnerReviewPlanQuery query);

    /** 详情，不存在抛「复审计划不存在或已删除」，越权抛 403 */
    FePartnerReviewPlan detail(Long id);

    /** 新增，返回主键 */
    Long create(PartnerReviewPlanCmd cmd);

    /** 通用修改（乐观锁；仅枚举校验，pending→in_progress 只能走这里） */
    void update(PartnerReviewPlanCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);

    /**
     * 复审完成动作（POST /partner/reviewPlan/complete）：
     * done + lastReviewDate=当日 + nextReviewDate=当日+30，落 result/score/notes；
     * 可选资质失效联动（expiredQualificationIds / revokedQualificationIds）。
     */
    void complete(PartnerReviewCompleteCmd cmd);
}