package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.market.admin.domain.entity.OaProductPrice;

import java.util.List;

/**
 * 产品价格方案 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaProductPriceMapper extends BaseMapper<OaProductPrice> {

    /**
     * 分页查询价格列表
     */
    List<OaProductPrice> selectList(@Param("priceName") String priceName,
                                      @Param("productId") String productId,
                                      @Param("status") Integer status);

    /**
     * 统计价格数量
     */
    long selectCount(@Param("priceName") String priceName,
                     @Param("productId") String productId,
                     @Param("status") Integer status);

}
