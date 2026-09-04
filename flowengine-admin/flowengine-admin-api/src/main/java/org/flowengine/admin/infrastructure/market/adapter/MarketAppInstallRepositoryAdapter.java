package org.flowengine.admin.infrastructure.market.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.market.entity.MarketAppInstallEntity;
import org.flowengine.admin.domain.model.market.repository.MarketAppInstallRepository;
import org.flowengine.admin.infrastructure.market.mapper.MarketAppInstallMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 应用市场-应用安装记录仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class MarketAppInstallRepositoryAdapter implements MarketAppInstallRepository {

    private final MarketAppInstallMapper marketAppInstallMapper;

    @Override
    public Optional<MarketAppInstallEntity> findById(Long id) {
        MarketAppInstallEntity entity = marketAppInstallMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<MarketAppInstallEntity> findByAppIdAndTenantId(Long appId, Long tenantId) {
        LambdaQueryWrapper<MarketAppInstallEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppInstallEntity::getAppId, appId);
        wrapper.eq(MarketAppInstallEntity::getTenantId, tenantId);
        MarketAppInstallEntity entity = marketAppInstallMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<MarketAppInstallEntity> findByTenantId(Long tenantId) {
        LambdaQueryWrapper<MarketAppInstallEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppInstallEntity::getTenantId, tenantId);
        return marketAppInstallMapper.selectList(wrapper);
    }

    @Override
    public List<Long> findInstalledAppIds(Long tenantId) {
        LambdaQueryWrapper<MarketAppInstallEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppInstallEntity::getTenantId, tenantId);
        wrapper.eq(MarketAppInstallEntity::getStatus, MarketAppInstallEntity.STATUS_INSTALLED);
        List<MarketAppInstallEntity> list = marketAppInstallMapper.selectList(wrapper);
        return list.stream()
                .map(MarketAppInstallEntity::getAppId)
                .collect(Collectors.toList());
    }

    @Override
    public Long save(MarketAppInstallEntity entity) {
        marketAppInstallMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(MarketAppInstallEntity entity) {
        return marketAppInstallMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return marketAppInstallMapper.deleteById(id) > 0;
    }

    @Override
    public boolean isInstalled(Long appId, Long tenantId) {
        LambdaQueryWrapper<MarketAppInstallEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppInstallEntity::getAppId, appId);
        wrapper.eq(MarketAppInstallEntity::getTenantId, tenantId);
        wrapper.eq(MarketAppInstallEntity::getStatus, MarketAppInstallEntity.STATUS_INSTALLED);
        return marketAppInstallMapper.selectCount(wrapper) > 0;
    }
}
