package org.flowengine.appbusiness.persistence.oaproject.market.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.repository.oaproject.market.MarketPriceRepository;
import org.flowengine.appbusiness.persistence.oaproject.market.mapper.FeMarketProductPriceMapper;
import org.flowengine.appbusiness.persistence.oaproject.market.mapper.FeMarketProductPriceLogMapper;
import org.flowengine.domain.po.oaproject.market.FeMarketProductPricePO;
import org.flowengine.domain.po.oaproject.market.FeMarketProductPriceLogPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 市场产品价格仓储实现（Infrastructure 层）
 *
 * @author 陈伟华
 */
@Repository
@RequiredArgsConstructor
public class MarketPriceRepositoryImpl implements MarketPriceRepository {

    private final FeMarketProductPriceMapper priceMapper;
    private final FeMarketProductPriceLogMapper priceLogMapper;

    @Override
    public List<FeMarketProductPricePO> selectPriceList() {
        return priceMapper.selectList(new LambdaQueryWrapper<>());
    }

    @Override
    public FeMarketProductPricePO selectPriceById(Long id) {
        return priceMapper.selectById(id);
    }

    @Override
    public void insertPrice(FeMarketProductPricePO po) {
        priceMapper.insert(po);
    }

    @Override
    public void updatePriceById(FeMarketProductPricePO po) {
        priceMapper.updateById(po);
    }

    @Override
    public void deletePriceById(Long id) {
        priceMapper.deleteById(id);
    }

    @Override
    public List<FeMarketProductPriceLogPO> selectPriceLogList() {
        return priceLogMapper.selectList(new LambdaQueryWrapper<>());
    }

    @Override
    public void insertPriceLog(FeMarketProductPriceLogPO po) {
        priceLogMapper.insert(po);
    }
}
