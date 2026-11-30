package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.OaProductPricePO;

/**
 * OA商品价格Mapper
 *
 */
@Mapper
public interface OaProductPriceMapper extends BaseMapper<OaProductPricePO> {
}
