package org.flowengine.admin.infrastructure.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.market.entity.OrderEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单Mapper接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface OrderMapper extends BaseMapper<OrderEntity> {

    @Select("SELECT * FROM fe_product_order WHERE order_no = #{orderNo} AND del_flag = '0'")
    OrderEntity selectByOrderNo(@Param("orderNo") String orderNo);

    @Select("SELECT * FROM fe_product_order WHERE user_id = #{userId} AND del_flag = '0' ORDER BY create_time DESC")
    List<OrderEntity> selectByUserId(@Param("userId") Long userId);

    @Select("<script>" +
            "SELECT * FROM fe_product_order WHERE del_flag = '0' " +
            "<if test='startDate != null'> AND create_time >= #{startDate} </if>" +
            "<if test='endDate != null'> AND create_time &lt;= #{endDate} </if>" +
            "ORDER BY create_time DESC" +
            "</script>")
    List<OrderEntity> selectByDateRange(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);

    @Select("SELECT COUNT(*) FROM fe_product_order WHERE del_flag = '0'")
    long selectTotalCount();

    @Select("SELECT COALESCE(SUM(amount), 0) FROM fe_product_order WHERE del_flag = '0'")
    BigDecimal selectTotalAmount();
}