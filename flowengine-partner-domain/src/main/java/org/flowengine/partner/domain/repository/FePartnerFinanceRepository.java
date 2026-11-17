package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerFinance;

import java.util.List;

/**
 * 伙伴财务快照仓储端口（契约 05 卷 §5.10 专项族 finance）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 投影只读（仅 finance/list，无增删改）⇒ 无 insert/update/delete。
 * 派生健康度由服务层内存计算+排序+分页，仓储只负责按伙伴批量取原始快照（禁止 N+1）。
 */
public interface FePartnerFinanceRepository {

    /**
     * 批量查指定伙伴集合的财务快照（只查未删除，按 partner_id 升序）。
     *
     * @param partnerIds null 表示不收敛（返回全部未删除，供 finance/list）；空列表返回空结果
     */
    List<FePartnerFinance> selectByPartnerIds(List<Long> partnerIds);
}