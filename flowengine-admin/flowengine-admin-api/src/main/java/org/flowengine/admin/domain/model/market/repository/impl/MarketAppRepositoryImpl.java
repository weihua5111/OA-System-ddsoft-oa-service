package org.flowengine.admin.domain.model.market.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.market.entity.MarketAppEntity;
import org.flowengine.admin.domain.model.market.repository.MarketAppRepository;
import org.flowengine.admin.infrastructure.market.mapper.MarketAppMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 应用市场-应用仓储实现
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class MarketAppRepositoryImpl implements MarketAppRepository {

    private final MarketAppMapper marketAppMapper;

    @Override
    public MarketAppEntity findById(Long id) {
        return marketAppMapper.selectById(id);
    }

    @Override
    public List<MarketAppEntity> findPage(String appGroup, String boutique, String recommend,
            String appName, String status, Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<MarketAppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(appGroup != null && !appGroup.isEmpty(), MarketAppEntity::getAppGroup, appGroup);
        wrapper.eq(boutique != null && !boutique.isEmpty(), MarketAppEntity::getBoutique, boutique);
        wrapper.eq(recommend != null && !recommend.isEmpty(), MarketAppEntity::getRecommend, recommend);
        wrapper.like(appName != null && !appName.isEmpty(), MarketAppEntity::getAppName, appName);
        wrapper.eq(status != null && !status.isEmpty(), MarketAppEntity::getStatus, status);
        wrapper.eq(MarketAppEntity::getStatus, MarketAppEntity.STATUS_ENABLED);
        wrapper.orderByAsc(MarketAppEntity::getSort);
        wrapper.orderByDesc(MarketAppEntity::getCreateTime);

        IPage<MarketAppEntity> page = new Page<>(pageNum, pageSize);
        return marketAppMapper.selectPage(page, wrapper).getRecords();
    }

    @Override
    public Long count(String appGroup, String boutique, String recommend, String appName, String status) {
        LambdaQueryWrapper<MarketAppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(appGroup != null && !appGroup.isEmpty(), MarketAppEntity::getAppGroup, appGroup);
        wrapper.eq(boutique != null && !boutique.isEmpty(), MarketAppEntity::getBoutique, boutique);
        wrapper.eq(recommend != null && !recommend.isEmpty(), MarketAppEntity::getRecommend, recommend);
        wrapper.like(appName != null && !appName.isEmpty(), MarketAppEntity::getAppName, appName);
        wrapper.eq(status != null && !status.isEmpty(), MarketAppEntity::getStatus, status);
        wrapper.eq(MarketAppEntity::getStatus, MarketAppEntity.STATUS_ENABLED);
        return marketAppMapper.selectCount(wrapper);
    }

    @Override
    public List<MarketAppEntity> findBoutiqueApps(Integer limit) {
        LambdaQueryWrapper<MarketAppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppEntity::getBoutique, MarketAppEntity.YES);
        wrapper.eq(MarketAppEntity::getStatus, MarketAppEntity.STATUS_ENABLED);
        wrapper.orderByAsc(MarketAppEntity::getSort);
        wrapper.last("LIMIT " + limit);
        return marketAppMapper.selectList(wrapper);
    }

    @Override
    public List<MarketAppEntity> findRecommendApps(Integer limit) {
        LambdaQueryWrapper<MarketAppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppEntity::getRecommend, MarketAppEntity.YES);
        wrapper.eq(MarketAppEntity::getStatus, MarketAppEntity.STATUS_ENABLED);
        wrapper.orderByAsc(MarketAppEntity::getSort);
        wrapper.last("LIMIT " + limit);
        return marketAppMapper.selectList(wrapper);
    }

    @Override
    public List<MarketAppEntity> findByAppGroup(String appGroup) {
        return marketAppMapper.selectByAppGroup(appGroup);
    }

    @Override
    public List<MarketAppEntity> search(String keyword, Integer limit) {
        return marketAppMapper.searchByKeyword(keyword, limit);
    }

    @Override
    public Long save(MarketAppEntity entity) {
        marketAppMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(MarketAppEntity entity) {
        return marketAppMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return marketAppMapper.deleteById(id) > 0;
    }

    @Override
    public boolean incrementInstallCount(Long id) {
        MarketAppEntity entity = new MarketAppEntity();
        entity.setId(id);
        MarketAppEntity existing = marketAppMapper.selectById(id);
        entity.setInstallCount(existing.getInstallCount() == null ? 1 : existing.getInstallCount() + 1);
        return marketAppMapper.updateById(entity) > 0;
    }
}
