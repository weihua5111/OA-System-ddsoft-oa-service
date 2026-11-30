package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.OaProductPO;

/**
 * OA商品Mapper
 *
 */
@Mapper
public interface OaProductMapper extends BaseMapper<OaProductPO> {
}
