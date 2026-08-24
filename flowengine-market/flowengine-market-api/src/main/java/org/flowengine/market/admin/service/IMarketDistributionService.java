package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.MarketDistributionBo;
import org.flowengine.market.admin.domain.entity.MarketDistribution;

/**
 * 市场分配 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IMarketDistributionService {

    /**
     * 分页查询市场分配列表
     */
    IPage<MarketDistribution> queryPageList(MarketDistributionBo bo);

    /**
     * 获取市场分配详情
     */
    MarketDistribution getById(String id);

    /**
     * 新增市场分配
     */
    Boolean insert(MarketDistributionBo bo);

    /**
     * 删除市场分配
     */
    Boolean deleteById(String id);

    /**
     * 批量分配
     */
    Boolean batchInsert(MarketDistributionBo bo);
}
