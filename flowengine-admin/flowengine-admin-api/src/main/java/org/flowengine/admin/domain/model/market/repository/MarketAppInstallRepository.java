package org.flowengine.admin.domain.model.market.repository;

import org.flowengine.admin.domain.model.market.entity.MarketAppInstallEntity;

import java.util.List;
import java.util.Optional;

/**
 * 应用市场-应用安装记录仓储接口
 *
 * @author 陈伟华
 */
public interface MarketAppInstallRepository {

    /**
     * 根据ID查询
     */
    Optional<MarketAppInstallEntity> findById(Long id);

    /**
     * 根据应用ID和租户ID查询安装记录
     */
    Optional<MarketAppInstallEntity> findByAppIdAndTenantId(Long appId, Long tenantId);

    /**
     * 查询租户已安装的应用
     */
    List<MarketAppInstallEntity> findByTenantId(Long tenantId);

    /**
     * 查询租户已安装的应用ID列表
     */
    List<Long> findInstalledAppIds(Long tenantId);

    /**
     * 保存安装记录
     */
    Long save(MarketAppInstallEntity entity);

    /**
     * 更新安装记录
     */
    boolean update(MarketAppInstallEntity entity);

    /**
     * 删除安装记录
     */
    boolean deleteById(Long id);

    /**
     * 检查应用是否已安装
     */
    boolean isInstalled(Long appId, Long tenantId);
}
