package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.domain.query.FePartnerMarketingCampaignQuery;

import java.util.Collection;

/**
 * 联合营销活动仓储端口（契约 04 卷通用资源 marketingCampaign / 附录 A.55，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerMarketingCampaignRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerMarketingCampaign> selectPage(int pageNum, int pageSize, FePartnerMarketingCampaignQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerMarketingCampaign selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerMarketingCampaign entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerMarketingCampaign entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
