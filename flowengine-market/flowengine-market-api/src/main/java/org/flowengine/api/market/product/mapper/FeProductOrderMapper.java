package org.flowengine.api.market.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.api.market.product.domain.FeProductOrderPO;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 产品订单Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface FeProductOrderMapper extends BaseMapper<FeProductOrderPO> {

    /**
     * 根据ID查询
     */
    @Select("SELECT * FROM fe_product_order WHERE id = #{id} AND del_flag = 0")
    FeProductOrderPO selectById(@Param("id") String id);

    /**
     * 根据订单编号查询
     */
    @Select("SELECT * FROM fe_product_order WHERE order_no = #{orderNo} AND del_flag = 0")
    FeProductOrderPO selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 分页查询订单列表
     */
    IPage<FeProductOrderPO> selectOrderPage(Page<FeProductOrderPO> page, @Param("query") FeProductOrderPO query);

    /**
     * 根据核销码查询
     */
    @Select("SELECT * FROM fe_product_order WHERE verify_code = #{verifyCode} AND del_flag = 0")
    FeProductOrderPO selectByVerifyCode(@Param("verifyCode") String verifyCode);

    /**
     * 更新支付状态
     */
    @Update("UPDATE fe_product_order SET pay_status = #{payStatus}, order_status = #{orderStatus}, " +
            "pay_time = #{payTime}, pay_method = #{payMethod}, transaction_id = #{transactionId}, " +
            "update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id} AND del_flag = 0")
    int updatePayStatus(@Param("id") String id,
                        @Param("payStatus") Integer payStatus,
                        @Param("orderStatus") Integer orderStatus,
                        @Param("payTime") LocalDateTime payTime,
                        @Param("payMethod") Integer payMethod,
                        @Param("transactionId") String transactionId,
                        @Param("updateBy") String updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 更新退款状态
     */
    @Update("UPDATE fe_product_order SET pay_status = #{payStatus}, order_status = #{orderStatus}, " +
            "refund_amount = #{refundAmount}, refund_reason = #{refundReason}, refund_time = #{refundTime}, " +
            "update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id} AND del_flag = 0")
    int updateRefundStatus(@Param("id") String id,
                           @Param("payStatus") Integer payStatus,
                           @Param("orderStatus") Integer orderStatus,
                           @Param("refundAmount") BigDecimal refundAmount,
                           @Param("refundReason") String refundReason,
                           @Param("refundTime") LocalDateTime refundTime,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    /**
     * 更新核销状态
     */
    @Update("UPDATE fe_product_order SET order_status = #{orderStatus}, writeoff_time = #{writeoffTime}, " +
            "writeoff_by = #{writeoffBy}, writeoff_user_id = #{writeoffUserId}, " +
            "update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id} AND del_flag = 0")
    int updateWriteoffStatus(@Param("id") String id,
                             @Param("orderStatus") Integer orderStatus,
                             @Param("writeoffTime") LocalDateTime writeoffTime,
                             @Param("writeoffBy") String writeoffBy,
                             @Param("writeoffUserId") Long writeoffUserId,
                             @Param("updateBy") String updateBy,
                             @Param("updateTime") LocalDateTime updateTime);

    /**
     * 更新订单状态为已取消
     */
    @Update("UPDATE fe_product_order SET order_status = #{orderStatus}, " +
            "update_by = #{updateBy}, update_time = #{updateTime} WHERE id = #{id} AND del_flag = 0")
    int updateOrderStatus(@Param("id") String id,
                          @Param("orderStatus") Integer orderStatus,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    /**
     * 统计总订单数
     */
    @Select("SELECT COUNT(*) FROM fe_product_order WHERE del_flag = 0")
    long countTotal();

    /**
     * 统计总金额
     */
    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM fe_product_order WHERE del_flag = 0")
    BigDecimal sumTotalAmount();

    /**
     * 统计待支付订单数
     */
    @Select("SELECT COUNT(*) FROM fe_product_order WHERE order_status = 0 AND del_flag = 0")
    long countPendingPayment();

    /**
     * 统计待支付金额
     */
    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM fe_product_order WHERE order_status = 0 AND del_flag = 0")
    BigDecimal sumPendingPaymentAmount();

    /**
     * 统计已支付订单数
     */
    @Select("SELECT COUNT(*) FROM fe_product_order WHERE order_status = 1 AND del_flag = 0")
    long countPaid();

    /**
     * 统计已支付金额
     */
    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM fe_product_order WHERE order_status = 1 AND del_flag = 0")
    BigDecimal sumPaidAmount();

    /**
     * 统计已完成订单数
     */
    @Select("SELECT COUNT(*) FROM fe_product_order WHERE order_status = 2 AND del_flag = 0")
    long countCompleted();

    /**
     * 统计已完成金额
     */
    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM fe_product_order WHERE order_status = 2 AND del_flag = 0")
    BigDecimal sumCompletedAmount();

    /**
     * 统计已取消订单数
     */
    @Select("SELECT COUNT(*) FROM fe_product_order WHERE order_status = 3 AND del_flag = 0")
    long countCancelled();

    /**
     * 统计已取消金额
     */
    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM fe_product_order WHERE order_status = 3 AND del_flag = 0")
    BigDecimal sumCancelledAmount();

    /**
     * 统计退款订单数
     */
    @Select("SELECT COUNT(*) FROM fe_product_order WHERE order_status = 4 AND del_flag = 0")
    long countRefunded();

    /**
     * 统计退款金额
     */
    @Select("SELECT COALESCE(SUM(refund_amount), 0) FROM fe_product_order WHERE order_status = 4 AND del_flag = 0")
    BigDecimal sumRefundedAmount();

    /**
     * 统计今日订单数
     */
    @Select("SELECT COUNT(*) FROM fe_product_order WHERE DATE(create_time) = CURDATE() AND del_flag = 0")
    long countTodayOrders();

    /**
     * 统计今日金额
     */
    @Select("SELECT COALESCE(SUM(pay_amount), 0) FROM fe_product_order WHERE DATE(create_time) = CURDATE() AND del_flag = 0")
    BigDecimal sumTodayAmount();

    /**
     * 导出订单查询
     */
    List<FeProductOrderPO> selectForExport(@Param("query") FeProductOrderPO query);
}
