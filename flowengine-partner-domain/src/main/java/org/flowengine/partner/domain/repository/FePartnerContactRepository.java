package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerContact;
import org.flowengine.partner.domain.query.FePartnerContactQuery;

import java.util.List;

/**
 * 伙伴联系人仓储端口（契约 00 卷分层纪律）。
 * 20261115-chenweihua：owner 档子资源，列表收敛由应用层算出可访问伙伴 id 集合后传入。
 */
public interface FePartnerContactRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerContact selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空（避免非法 IN ()）
     */
    PageResult<FePartnerContact> selectPage(int pageNum, int pageSize, FePartnerContactQuery query,
                                            List<Long> scopePartnerIds);

    /** 新增，返回主键 */
    Long insert(FePartnerContact entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerContact entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(List<Long> ids);

    /**
     * 清除同伙伴其它主联系人标志（isPrimary 服务端收敛，保证每伙伴至多一个主联系人）。
     *
     * @param partnerId 所属伙伴
     * @param excludeId 排除的主键（改自身时传自身 id，新建传 null）
     * @return 影响行数
     */
    int clearPrimary(Long partnerId, Long excludeId);
}