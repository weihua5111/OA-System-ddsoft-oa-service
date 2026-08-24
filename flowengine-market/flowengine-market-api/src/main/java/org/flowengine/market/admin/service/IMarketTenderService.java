package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.MarketTenderBo;
import org.flowengine.market.admin.domain.bo.MarketTenderBidBo;
import org.flowengine.market.admin.domain.entity.MarketTender;
import org.flowengine.market.admin.domain.entity.MarketTenderBid;

/**
 * 招标 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IMarketTenderService {

    /**
     * 分页查询招标列表
     */
    IPage<MarketTender> queryPageList(MarketTenderBo bo);

    /**
     * 获取招标详情
     */
    MarketTender getById(String id);

    /**
     * 新增招标
     */
    Boolean insert(MarketTenderBo bo);

    /**
     * 修改招标
     */
    Boolean update(MarketTenderBo bo);

    /**
     * 删除招标
     */
    Boolean deleteById(String id);

    /**
     * 报名投标
     */
    Boolean apply(MarketTenderBidBo bo);

    /**
     * 获取投标列表
     */
    IPage<MarketTenderBid> queryBidPageList(String tenderId, MarketTenderBidBo bo);

    /**
     * 审核投标
     */
    Boolean auditBid(String bidId, MarketTenderBidBo bo);
}
