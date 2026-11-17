package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOffPortalDeal;
import org.flowengine.partner.domain.query.FePartnerOffPortalDealQuery;

import java.util.Collection;
import java.util.List;

/**
 * 体外报备仓储端口（契约 04 卷通用资源 offPortalDeal / 附录 A.56，owner 档）。
 * 20261116-chenweihua：受理守卫需机会号归因聚合与同伙伴同客户生效报备查重（公司全量，不收敛）。
 */
public interface FePartnerOffPortalDealRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerOffPortalDeal> selectPage(int pageNum, int pageSize, FePartnerOffPortalDealQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerOffPortalDeal selectById(Long id);

    /** 按机会号查全部未删除报备（归因合计守卫用，公司全量） */
    List<FePartnerOffPortalDeal> selectByOpportunityId(String opportunityId);

    /** 按伙伴+客户查已受理报备（保护期查重守卫用，公司全量） */
    List<FePartnerOffPortalDeal> selectAcceptedByPartnerAndCustomer(Long partnerId, String customer);

    /** 新增，返回主键 */
    Long insert(FePartnerOffPortalDeal entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerOffPortalDeal entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
