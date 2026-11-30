package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.OaProductOrderPO;

/**
 * OA商品订单Mapper
 *
 */
@Mapper
public interface OaProductOrderMapper extends BaseMapper<OaProductOrderPO> {
}
