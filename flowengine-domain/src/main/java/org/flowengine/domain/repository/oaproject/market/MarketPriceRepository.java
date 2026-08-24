package org.flowengine.domain.repository.oaproject.market;

import org.flowengine.domain.po.oaproject.market.FeMarketProductPricePO;
import org.flowengine.domain.po.oaproject.market.FeMarketProductPriceLogPO;

import java.util.List;

/**
 * 市场产品价格仓储接口（定义在 Domain 层，委托 Infrastructure 实现）
 *
 * @author 陈伟华
 */
public interface MarketPriceRepository {

    /**
     * 查询所有价格列表
     */
    List<FeMarketProductPricePO> selectPriceList();

    /**
     * 根据ID查询价格
     */
    FeMarketProductPricePO selectPriceById(Long id);

    /**
     * 插入价格
     */
    void insertPrice(FeMarketProductPricePO po);

    /**
     * 更新价格
     */
    void updatePriceById(FeMarketProductPricePO po);

    /**
     * 删除价格
     */
    void deletePriceById(Long id);

    // ==================== 价格日志相关 ====================

    /**
     * 查询所有价格日志
     */
    List<FeMarketProductPriceLogPO> selectPriceLogList();

    /**
     * 插入价格日志
     */
    void insertPriceLog(FeMarketProductPriceLogPO po);
}