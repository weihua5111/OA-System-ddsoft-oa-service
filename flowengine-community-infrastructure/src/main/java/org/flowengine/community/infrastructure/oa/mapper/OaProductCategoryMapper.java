package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.OaProductCategoryPO;

/**
 * OA商品分类Mapper
 *
 */
@Mapper
public interface OaProductCategoryMapper extends BaseMapper<OaProductCategoryPO> {
}
