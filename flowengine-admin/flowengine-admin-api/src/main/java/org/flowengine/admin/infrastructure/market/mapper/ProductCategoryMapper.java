package org.flowengine.admin.infrastructure.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.market.entity.ProductCategoryEntity;

/**
 * 产品分类Mapper接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface ProductCategoryMapper extends BaseMapper<ProductCategoryEntity> {
}