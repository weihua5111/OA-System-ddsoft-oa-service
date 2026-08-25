package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.market.admin.domain.entity.OaProductPriceLog;

import java.util.List;

/**
 * 产品价格变更日志 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaProductPriceLogMapper extends BaseMapper<OaProductPriceLog> {

    @Select("SELECT * FROM oa_product_price_log WHERE price_id = #{priceId} ORDER BY create_time DESC")
    List<OaProductPriceLog> selectByPriceId(@Param("priceId") String priceId);

}
