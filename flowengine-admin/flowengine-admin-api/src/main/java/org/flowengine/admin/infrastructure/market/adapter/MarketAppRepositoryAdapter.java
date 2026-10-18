package org.flowengine.admin.infrastructure.market.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.market.entity.MarketAppEntity;
import org.flowengine.admin.domain.model.market.repository.MarketAppRepository;
import org.flowengine.admin.infrastructure.market.mapper.MarketAppMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 应用市场-应用仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class MarketAppRepositoryAdapter implements MarketAppRepository {

    private final MarketAppMapper marketAppMapper;

    @Override
    public Optional<MarketAppEntity> findById(Long id) {
        MarketAppEntity entity = marketAppMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<MarketAppEntity> findPage(String appGroup, String boutique, String recommend, String appName, String status, Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<MarketAppEntity> wrapper = new LambdaQueryWrapper<>();
        if (appGroup != null) {
            wrapper.eq(MarketAppEntity::getAppGroup, appGroup);
        }
        if (boutique != null) {
            wrapper.eq(MarketAppEntity::getBoutique, boutique);
        }
        if (recommend != null) {
            wrapper.eq(MarketAppEntity::getRecommend, recommend);
        }
        if (appName != null) {
            wrapper.like(MarketAppEntity::getAppName, appName);
        }
        if (status != null) {
            wrapper.eq(MarketAppEntity::getStatus, status);
        }
        wrapper.orderByDesc(MarketAppEntity::getSort, MarketAppEntity::getCreateTime);
        
        IPage<MarketAppEntity> page = new Page<>(pageNum, pageSize);
        IPage<MarketAppEntity> result = marketAppMapper.selectPage(page, wrapper);
        return result.getRecords();
    }

    @Override
    public Long count(String appGroup, String boutique, String recommend, String appName, String status) {
        LambdaQueryWrapper<MarketAppEntity> wrapper = new LambdaQueryWrapper<>();
        if (appGroup != null) {
            wrapper.eq(MarketAppEntity::getAppGroup, appGroup);
        }
        if (boutique != null) {
            wrapper.eq(MarketAppEntity::getBoutique, boutique);
        }
        if (recommend != null) {
            wrapper.eq(MarketAppEntity::getRecommend, recommend);
        }
        if (appName != null) {
            wrapper.like(MarketAppEntity::getAppName, appName);
        }
        if (status != null) {
            wrapper.eq(MarketAppEntity::getStatus, status);
        }
        return marketAppMapper.selectCount(wrapper);
    }

    @Override
    public List<MarketAppEntity> findBoutiqueApps(Integer limit) {
        // R3-034：limit 兜底并夹紧上界 50，避免超大值拉全量精品应用
        int safeLimit = (limit == null || limit <= 0) ? 20 : Math.min(limit, 50);
        LambdaQueryWrapper<MarketAppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppEntity::getBoutique, MarketAppEntity.YES);
        wrapper.eq(MarketAppEntity::getStatus, MarketAppEntity.STATUS_ENABLED);
        wrapper.orderByDesc(MarketAppEntity::getSort, MarketAppEntity::getCreateTime);
        wrapper.last("LIMIT " + safeLimit);
        return marketAppMapper.selectList(wrapper);
    }

    @Override
    public List<MarketAppEntity> findRecommendApps(Integer limit) {
        // R3-035：limit 兜底并夹紧上界 50，避免超大值拉全量推荐应用
        int safeLimit = (limit == null || limit <= 0) ? 20 : Math.min(limit, 50);
        LambdaQueryWrapper<MarketAppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppEntity::getRecommend, MarketAppEntity.YES);
        wrapper.eq(MarketAppEntity::getStatus, MarketAppEntity.STATUS_ENABLED);
        wrapper.orderByDesc(MarketAppEntity::getSort, MarketAppEntity::getCreateTime);
        wrapper.last("LIMIT " + safeLimit);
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
        MarketAppEntity entity = marketAppMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setInstallCount(entity.getInstallCount() + 1);
        return marketAppMapper.updateById(entity) > 0;
    }
}
