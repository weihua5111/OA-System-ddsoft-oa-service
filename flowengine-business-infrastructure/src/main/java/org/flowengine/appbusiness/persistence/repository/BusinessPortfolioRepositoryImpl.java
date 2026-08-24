package org.flowengine.appbusiness.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.business.domain.repository.BusinessPortfolioRepository;
import org.flowengine.appbusiness.persistence.mapper.FeBusinessPortfolioMapper;
import org.flowengine.appbusiness.persistence.mapper.FeBusinessConfigMapper;
import org.flowengine.appbusiness.persistence.mapper.FeBusinessSpecialMapper;
import org.flowengine.business.domain.po.FeBusinessPortfolioPO;
import org.flowengine.business.domain.po.FeBusinessConfigPO;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 业务组合仓储实现（Infrastructure 层）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class BusinessPortfolioRepositoryImpl implements BusinessPortfolioRepository {

    private final FeBusinessPortfolioMapper portfolioMapper;
    private final FeBusinessConfigMapper configMapper;
    private final FeBusinessSpecialMapper specialMapper;

    @Override
    public IPage<FeBusinessPortfolioPO> selectPage(Page<FeBusinessPortfolioPO> page, FeBusinessPortfolioPO dto) {
        return portfolioMapper.selectPortfolioPage(page, dto);
    }

    @Override
    public FeBusinessPortfolioPO selectById(Long id) {
        return portfolioMapper.selectPortfolioById(id);
    }

    @Override
    public FeBusinessPortfolioPO selectByCode(String portfolioCode) {
        return portfolioMapper.selectPortfolioByCode(portfolioCode);
    }

    @Override
    public Integer selectCountBySpecialId(Long specialId) {
        return portfolioMapper.selectPortfolioCountBySpecialId(specialId);
    }

    @Override
    public List<FeBusinessPortfolioPO> selectBySpecialIds(List<Long> specialIds) {
        if (specialIds == null || specialIds.isEmpty()) {
            return List.of();
        }
        return portfolioMapper.selectList(
            new LambdaQueryWrapper<FeBusinessPortfolioPO>()
                .in(FeBusinessPortfolioPO::getId, specialIds)
        );
    }

    @Override
    public List<FeBusinessPortfolioPO> selectAllEnabled() {
        return portfolioMapper.selectList(
            new LambdaQueryWrapper<FeBusinessPortfolioPO>()
                .eq(FeBusinessPortfolioPO::getEnabled, true)
                .orderByAsc(FeBusinessPortfolioPO::getSort)
        );
    }

    @Override
    public List<FeBusinessConfigPO> selectConfigsByEnabled() {
        return configMapper.selectList(
            new LambdaQueryWrapper<FeBusinessConfigPO>()
                .eq(FeBusinessConfigPO::getEnabled, true)
                .orderByAsc(FeBusinessConfigPO::getSort)
        );
    }

    @Override
    public List<FeBusinessSpecialPO> selectSpecialsByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return specialMapper.selectList(
            new LambdaQueryWrapper<FeBusinessSpecialPO>()
                .in(FeBusinessSpecialPO::getId, ids)
        );
    }

    @Override
    public Integer selectConfigCount() {
        Long count = configMapper.selectCount(null);
        return count != null ? count.intValue() : 0;
    }

    @Override
    public FeBusinessSpecialPO selectSpecialById(Long id) {
        return specialMapper.selectSpecialById(id);
    }

    @Override
    public void insert(FeBusinessPortfolioPO po) {
        portfolioMapper.insert(po);
    }

    @Override
    public void updateById(FeBusinessPortfolioPO po) {
        portfolioMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        portfolioMapper.deleteById(id);
    }
}
