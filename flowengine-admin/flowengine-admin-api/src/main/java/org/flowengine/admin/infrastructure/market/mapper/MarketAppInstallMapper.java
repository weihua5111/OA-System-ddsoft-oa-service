package org.flowengine.admin.infrastructure.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.market.entity.MarketAppInstallEntity;

/**
 * 应用市场-应用安装记录Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface MarketAppInstallMapper extends BaseMapper<MarketAppInstallEntity> {

    /**
     * 根据应用ID和租户ID查询安装记录
     */
    MarketAppInstallEntity selectByAppIdAndTenantId(@Param("appId") Long appId, @Param("tenantId") Long tenantId);

    /**
     * 查询租户已安装的应用
     */
    java.util.List<MarketAppInstallEntity> selectByTenantId(@Param("tenantId") Long tenantId);

    /**
     * 查询租户已安装的应用ID
     */
    java.util.List<Long> selectInstalledAppIds(@Param("tenantId") Long tenantId);
}
