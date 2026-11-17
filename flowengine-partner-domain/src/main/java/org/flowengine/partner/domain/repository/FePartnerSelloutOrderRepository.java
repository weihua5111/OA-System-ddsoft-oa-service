package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSelloutOrder;
import org.flowengine.partner.domain.query.FePartnerSelloutOrderQuery;

import java.util.List;

/**
 * 终端动销订单仓储端口（契约 03 卷 §3.3 sellout + ship/receive/return）。
 * 20261116-chenweihua：父伙伴 owner 档子资源，列表收敛由应用层算出可访问伙伴 id 集合后传入。
 */
public interface FePartnerSelloutOrderRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerSelloutOrder selectById(Long id);

    /**
     * 分页查。
     *
     * @param scopePartnerIds 可访问伙伴 id 集合：null 表示不收敛（超管 all），
     *                        非空列表表示 partner_id IN (集合)；调用方保证非 null 时必非空
     */
    PageResult<FePartnerSelloutOrder> selectPage(int pageNum, int pageSize, FePartnerSelloutOrderQuery query,
                                                 List<Long> scopePartnerIds);

    /** 未删除订单总数（orderNo 流水号用） */
    long countAll();

    /** 新增，返回主键 */
    Long insert(FePartnerSelloutOrder entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerSelloutOrder entity);
}