package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerContribution;

import java.util.List;

/**
 * 伙伴采购贡献仓储端口（契约 05 卷 §5.10 专项族 analytics）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 投影只读（analytics/list、concentration、peer，无增删改）⇒ 无 insert/update/delete。
 * RFM/强度/风险等派生由服务层跨域合成+内存排序+分页，仓储只负责取原始贡献（禁止 N+1）。
 */
public interface FePartnerContributionRepository {

    /**
     * 批量查指定伙伴集合的采购贡献（只查未删除，按 partner_id 升序）。
     *
     * @param partnerIds null 表示不收敛（返回全部未删除，供 analytics/list）；空列表返回空结果
     */
    List<FePartnerContribution> selectByPartnerIds(List<Long> partnerIds);
}