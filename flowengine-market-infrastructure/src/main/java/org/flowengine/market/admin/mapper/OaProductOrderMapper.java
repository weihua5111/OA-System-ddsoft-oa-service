package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.market.admin.domain.entity.OaProductOrder;

import java.math.BigDecimal;
import java.util.List;

/**
 * 产品订单 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaProductOrderMapper extends BaseMapper<OaProductOrder> {

    /**
     * 分页查询订单
     */
    List<OaProductOrder> selectOrderPage(@Param("page") Object page, @Param("order") OaProductOrder order);

    /**
     * 导出订单查询
     */
    List<OaProductOrder> selectForExport(@Param("order") OaProductOrder order);

    /**
     * 更新订单状态
     */
    int updateOrderStatus(@Param("id") String id, @Param("status") Integer status,
                          @Param("updateBy") String updateBy, @Param("updateTime") Object updateTime);

    // ==================== 统计方法 ====================

    @Select("SELECT COUNT(*) FROM oa_product_order WHERE del_flag = 0")
    long countTotal();

    @Select("SELECT COALESCE(SUM(amount_money), 0) FROM oa_product_order WHERE del_flag = 0")
    BigDecimal sumTotalAmount();

    @Select("SELECT COUNT(*) FROM oa_product_order WHERE del_flag = 0 AND status = 0")
    long countPendingPayment();

    @Select("SELECT COALESCE(SUM(amount_money), 0) FROM oa_product_order WHERE del_flag = 0 AND status = 0")
    BigDecimal sumPendingPaymentAmount();

    @Select("SELECT COUNT(*) FROM oa_product_order WHERE del_flag = 0 AND status = 1")
    long countPaid();

    @Select("SELECT COALESCE(SUM(amount_money), 0) FROM oa_product_order WHERE del_flag = 0 AND status = 1")
    BigDecimal sumPaidAmount();

    @Select("SELECT COUNT(*) FROM oa_product_order WHERE del_flag = 0 AND status = 2")
    long countCompleted();

    @Select("SELECT COALESCE(SUM(amount_money), 0) FROM oa_product_order WHERE del_flag = 0 AND status = 2")
    BigDecimal sumCompletedAmount();

    @Select("SELECT COUNT(*) FROM oa_product_order WHERE del_flag = 0 AND status = 4")
    long countCancelled();

    @Select("SELECT COALESCE(SUM(amount_money), 0) FROM oa_product_order WHERE del_flag = 0 AND status = 4")
    BigDecimal sumCancelledAmount();

    @Select("SELECT COUNT(*) FROM oa_product_order WHERE del_flag = 0 AND status = 3")
    long countRefunded();

    @Select("SELECT COALESCE(SUM(amount_money), 0) FROM oa_product_order WHERE del_flag = 0 AND status = 3")
    BigDecimal sumRefundedAmount();

    @Select("SELECT COUNT(*) FROM oa_product_order WHERE del_flag = 0 AND DATE(create_time) = CURDATE()")
    long countTodayOrders();

    @Select("SELECT COALESCE(SUM(amount_money), 0) FROM oa_product_order WHERE del_flag = 0 AND DATE(create_time) = CURDATE()")
    BigDecimal sumTodayAmount();

    /**
     * 根据外部交易号查询
     */
    List<OaProductOrder> getByOutTradeNo(@Param("outTradeNo") String outTradeNo);

    /**
     * 根据支付宝临时订单号查询
     */
    List<OaProductOrder> getByZfbTemporaryOrder(@Param("outTradeNo") String outTradeNo);

    /**
     * 更新支付状态
     */
    int updatePayStatus(@Param("id") String id, @Param("status") Integer status, @Param("payStatus") Integer payStatus,
                        @Param("payTime") Object payTime, @Param("payMethod") Integer payMethod,
                        @Param("transactionId") String transactionId, @Param("updateBy") String updateBy,
                        @Param("updateTime") Object updateTime);

    /**
     * 更新退款状态
     */
    int updateRefundStatus(@Param("id") String id, @Param("orderStatus") Integer orderStatus,
                           @Param("payStatus") Integer payStatus, @Param("refundAmount") BigDecimal refundAmount,
                           @Param("refundReason") String refundReason, @Param("refundTime") Object refundTime,
                           @Param("updateBy") String updateBy, @Param("updateTime") Object updateTime);

    /**
     * 根据核销码查询
     */
    OaProductOrder selectByVerifyCode(@Param("verifyCode") String verifyCode);

    /**
     * 更新核销状态
     */
    int updateWriteoffStatus(@Param("id") String id, @Param("status") Integer status,
                             @Param("writeoffTime") Object writeoffTime, @Param("writeoffBy") String writeoffBy,
                             @Param("updateBy") String updateBy, @Param("updateTime") Object updateTime);

}
