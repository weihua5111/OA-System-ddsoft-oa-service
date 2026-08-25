package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.market.admin.domain.entity.MarketAppSettings;

/**
 * 应用市场设置 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketAppSettingsMapper extends BaseMapper<MarketAppSettings> {

    /**
     * 获取生效的应用市场配置
     */
    MarketAppSettings selectActiveConfig(@Param("marketType") String marketType);
}
