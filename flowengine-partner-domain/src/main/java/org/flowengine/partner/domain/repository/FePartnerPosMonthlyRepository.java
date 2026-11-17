package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPosMonthly;
import org.flowengine.partner.domain.query.FePartnerPosMonthlyQuery;

import java.util.List;

/**
 * POS 月度汇总仓储端口（契约 03 卷 §3.3 pos/list；退货动作回写当月 returns）。
 * 20261116-chenweihua：父伙伴 owner 档子资源；(partner_id, month) 部分唯一，按伙伴+月 upsert。
 */
public interface FePartnerPosMonthlyRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPosMonthly selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空
     */
    PageResult<FePartnerPosMonthly> selectPage(int pageNum, int pageSize, FePartnerPosMonthlyQuery query,
                                               List<Long> scopePartnerIds);

    /** 按伙伴+月份查唯一行（只查未删除），不存在返回 null */
    FePartnerPosMonthly selectByPartnerIdAndMonth(Long partnerId, String month);

    /** 新增，返回主键 */
    Long insert(FePartnerPosMonthly entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPosMonthly entity);
}