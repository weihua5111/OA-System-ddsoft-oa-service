package org.flowengine.appbusiness.persistence.oaproject.market.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.repository.oaproject.market.MarketProductRepository;
import org.flowengine.appbusiness.persistence.oaproject.market.mapper.FeMarketProductMapper;
import org.flowengine.appbusiness.persistence.oaproject.market.mapper.FeMarketProductCategoryMapper;
import org.flowengine.domain.po.oaproject.market.FeMarketProductPO;
import org.flowengine.domain.po.oaproject.market.FeMarketProductCategoryPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 市场产品仓储实现（Infrastructure 层）
 *
 * @author 陈伟华
 */
@Repository
@RequiredArgsConstructor
public class MarketProductRepositoryImpl implements MarketProductRepository {

    private final FeMarketProductMapper productMapper;
    private final FeMarketProductCategoryMapper categoryMapper;

    @Override
    public List<FeMarketProductPO> selectList() {
        return productMapper.selectList(new LambdaQueryWrapper<>());
    }

    @Override
    public FeMarketProductPO selectById(Long id) {
        return productMapper.selectById(id);
    }

    @Override
    public void insert(FeMarketProductPO po) {
        productMapper.insert(po);
    }

    @Override
    public void updateById(FeMarketProductPO po) {
        productMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        productMapper.deleteById(id);
    }

    @Override
    public List<FeMarketProductCategoryPO> selectCategoryList() {
        return categoryMapper.selectList(new LambdaQueryWrapper<>());
    }

    @Override
    public FeMarketProductCategoryPO selectCategoryById(Long id) {
        return categoryMapper.selectById(id);
    }

    @Override
    public void insertCategory(FeMarketProductCategoryPO po) {
        categoryMapper.insert(po);
    }

    @Override
    public void updateCategoryById(FeMarketProductCategoryPO po) {
        categoryMapper.updateById(po);
    }

    @Override
    public void deleteCategoryById(Long id) {
        categoryMapper.deleteById(id);
    }
}
