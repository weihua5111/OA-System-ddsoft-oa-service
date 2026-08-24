package org.flowengine.domain.repository.oaproject.market;

import org.flowengine.domain.po.oaproject.market.FeMarketProductOrderPO;

import java.util.List;

/**
 * 市场订单仓储接口（定义在 Domain 层，委托 Infrastructure 实现）
 *
 * @author 陈伟华
 */
public interface MarketOrderRepository {

    /**
     * 查询所有订单列表
     */
    List<FeMarketProductOrderPO> selectOrderList();

    /**
     * 根据ID查询订单
     */
    FeMarketProductOrderPO selectOrderById(Long id);

    /**
     * 插入订单
     */
    void insertOrder(FeMarketProductOrderPO po);

    /**
     * 更新订单
     */
    void updateOrderById(FeMarketProductOrderPO po);

    /**
     * 删除订单
     */
    void deleteOrderById(Long id);
}