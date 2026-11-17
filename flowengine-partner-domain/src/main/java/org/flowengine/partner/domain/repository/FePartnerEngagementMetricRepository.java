package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.query.FePartnerEngagementMetricQuery;

import java.util.List;

/**
 * 伙伴参与度指标仓储端口（契约 00 卷分层纪律）。
 * 20261116-chenweihua：owner 档子资源，列表收敛由应用层算出可访问伙伴 id 集合后传入。
 * 本资源是 health 健康度行的键，selectByPartnerIds 供批量加载。
 */
public interface FePartnerEngagementMetricRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerEngagementMetric selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空
     */
    PageResult<FePartnerEngagementMetric> selectPage(int pageNum, int pageSize, FePartnerEngagementMetricQuery query,
                                                     List<Long> scopePartnerIds);

    /** 新增，返回主键 */
    Long insert(FePartnerEngagementMetric entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerEngagementMetric entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(List<Long> ids);

    /**
     * 批量查指定伙伴集合的参与度指标（只查未删除），供 health 批量加载（禁止 N+1）。
     *
     * @param partnerIds null 表示不收敛（返回全部未删除）；空列表返回空结果
     */
    List<FePartnerEngagementMetric> selectByPartnerIds(List<Long> partnerIds);
}
