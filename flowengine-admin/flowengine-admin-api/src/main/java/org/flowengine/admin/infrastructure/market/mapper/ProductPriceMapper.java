package org.flowengine.admin.infrastructure.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.market.entity.PriceEntity;

import java.util.List;

/**
 * 产品价格Mapper接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface ProductPriceMapper extends BaseMapper<PriceEntity> {

    @Select("SELECT * FROM fe_product_price WHERE product_id = #{productId} AND del_flag = '0' ORDER BY sort ASC")
    List<PriceEntity> selectByProductId(@Param("productId") Long productId);

    @Select("SELECT * FROM fe_product_price WHERE sku_code = #{skuCode} AND del_flag = '0'")
    PriceEntity selectBySkuCode(@Param("skuCode") String skuCode);
}
