package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.market.admin.domain.entity.MarketLoginConfig;

/**
 * 登录配置 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketLoginConfigMapper extends BaseMapper<MarketLoginConfig> {
}
