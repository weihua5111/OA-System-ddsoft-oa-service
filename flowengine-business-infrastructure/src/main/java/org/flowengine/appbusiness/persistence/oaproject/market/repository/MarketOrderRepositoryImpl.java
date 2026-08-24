package org.flowengine.appbusiness.persistence.oaproject.market.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.repository.oaproject.market.MarketOrderRepository;
import org.flowengine.appbusiness.persistence.oaproject.market.mapper.FeMarketProductOrderMapper;
import org.flowengine.domain.po.oaproject.market.FeMarketProductOrderPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 市场订单仓储实现（Infrastructure 层）
 *
 * @author 陈伟华
 */
@Repository
@RequiredArgsConstructor
public class MarketOrderRepositoryImpl implements MarketOrderRepository {

    private final FeMarketProductOrderMapper orderMapper;

    @Override
    public List<FeMarketProductOrderPO> selectOrderList() {
        return orderMapper.selectList(new LambdaQueryWrapper<>());
    }

    @Override
    public FeMarketProductOrderPO selectOrderById(Long id) {
        return orderMapper.selectById(id);
    }

    @Override
    public void insertOrder(FeMarketProductOrderPO po) {
        orderMapper.insert(po);
    }

    @Override
    public void updateOrderById(FeMarketProductOrderPO po) {
        orderMapper.updateById(po);
    }

    @Override
    public void deleteOrderById(Long id) {
        orderMapper.deleteById(id);
    }
}
