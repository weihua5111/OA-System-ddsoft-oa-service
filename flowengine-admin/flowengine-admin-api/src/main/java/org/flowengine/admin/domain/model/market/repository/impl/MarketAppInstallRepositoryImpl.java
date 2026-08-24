package org.flowengine.admin.domain.model.market.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.market.entity.MarketAppInstallEntity;
import org.flowengine.admin.domain.model.market.repository.MarketAppInstallRepository;
import org.flowengine.admin.infrastructure.market.mapper.MarketAppInstallMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 应用市场-应用安装记录仓储实现
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class MarketAppInstallRepositoryImpl implements MarketAppInstallRepository {

    private final MarketAppInstallMapper installMapper;

    @Override
    public MarketAppInstallEntity findById(Long id) {
        return installMapper.selectById(id);
    }

    @Override
    public MarketAppInstallEntity findByAppIdAndTenantId(Long appId, Long tenantId) {
        return installMapper.selectByAppIdAndTenantId(appId, tenantId);
    }

    @Override
    public List<MarketAppInstallEntity> findByTenantId(Long tenantId) {
        return installMapper.selectByTenantId(tenantId);
    }

    @Override
    public List<Long> findInstalledAppIds(Long tenantId) {
        return installMapper.selectInstalledAppIds(tenantId);
    }

    @Override
    public Long save(MarketAppInstallEntity entity) {
        installMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(MarketAppInstallEntity entity) {
        return installMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return installMapper.deleteById(id) > 0;
    }

    @Override
    public boolean isInstalled(Long appId, Long tenantId) {
        MarketAppInstallEntity record = installMapper.selectByAppIdAndTenantId(appId, tenantId);
        return record != null && MarketAppInstallEntity.STATUS_INSTALLED.equals(record.getStatus());
    }
}
