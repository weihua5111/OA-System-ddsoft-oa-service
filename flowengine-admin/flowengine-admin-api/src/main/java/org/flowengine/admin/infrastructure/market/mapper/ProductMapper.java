package org.flowengine.admin.infrastructure.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.market.entity.ProductEntity;

import java.util.List;

/**
 * 产品Mapper接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface ProductMapper extends BaseMapper<ProductEntity> {

    @Select("SELECT * FROM fe_product WHERE category_id = #{categoryId} AND del_flag = '0' ORDER BY sort ASC")
    List<ProductEntity> selectByCategoryId(@Param("categoryId") Long categoryId);

    @Select("SELECT * FROM fe_product WHERE status = #{status} AND del_flag = '0' ORDER BY sort ASC")
    List<ProductEntity> selectByStatus(@Param("status") String status);
}