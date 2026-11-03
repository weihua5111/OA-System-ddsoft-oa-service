package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCampaignLog;
import org.flowengine.crm.domain.query.CampaignLogQuery;

/**
 * 营销活动日志仓储端口。
 * 20261030-chenweihua：领域层只认这个端口；实现落在基础设施侧，零 XML、零裸 SQL。
 */
public interface FeCrmCampaignLogRepository {

    /** 按活动分页查（只查未删除），按发布时间倒序 */
    PageResult<FeCrmCampaignLog> selectPage(int pageNum, int pageSize, CampaignLogQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmCampaignLog selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FeCrmCampaignLog entity);

    /** 逻辑删除（del_flag 置 '1'），返回影响行数 */
    int deleteById(Long id);
}
