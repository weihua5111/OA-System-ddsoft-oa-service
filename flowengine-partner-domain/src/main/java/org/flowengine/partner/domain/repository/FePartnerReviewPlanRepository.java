package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.query.FePartnerReviewPlanQuery;

import java.util.List;

/**
 * 伙伴复审计划仓储端口（契约 00 卷分层纪律）。
 * 20261116-chenweihua：owner 档子资源，列表收敛由应用层算出可访问伙伴 id 集合后传入。
 */
public interface FePartnerReviewPlanRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerReviewPlan selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空
     */
    PageResult<FePartnerReviewPlan> selectPage(int pageNum, int pageSize, FePartnerReviewPlanQuery query,
                                               List<Long> scopePartnerIds);

    /** 新增，返回主键 */
    Long insert(FePartnerReviewPlan entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerReviewPlan entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(List<Long> ids);

    /** 查指定伙伴的全部复审计划（只查未删除，按创建时间序） */
    List<FePartnerReviewPlan> selectByPartnerId(Long partnerId);

    /**
     * 批量查指定伙伴集合的复审计划（只查未删除），供 health 批量加载（禁止 N+1）。
     *
     * @param partnerIds null 表示不收敛（返回全部未删除）；空列表返回空结果
     */
    List<FePartnerReviewPlan> selectByPartnerIds(List<Long> partnerIds);
}
