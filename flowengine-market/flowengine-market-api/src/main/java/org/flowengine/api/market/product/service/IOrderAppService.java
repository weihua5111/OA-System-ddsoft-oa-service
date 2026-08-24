package org.flowengine.api.market.product.service;

import jakarta.servlet.http.HttpServletResponse;
import org.flowengine.api.market.product.dto.*;

import java.util.List;

/**
 * 订单应用服务接口
 *
 * @author 陈伟华
 */
public interface IOrderAppService {

    /**
     * 查询订单列表
     */
    OrderListResp listOrders(OrderQueryDTO query);

    /**
     * 获取订单详情
     */
    OrderDTO getOrderDetail(String id);

    /**
     * 支付订单
     */
    void payOrder(OrderPayDTO dto);

    /**
     * 退款订单
     */
    void refundOrder(OrderRefundDTO dto);

    /**
     * 核销订单
     */
    void writeoffOrder(OrderWriteoffDTO dto);

    /**
     * 取消订单
     */
    void cancelOrder(String id, String reason);

    /**
     * 导出订单
     */
    void exportOrders(OrderQueryDTO query, HttpServletResponse response);

    /**
     * 获取订单统计
     */
    OrderStatisticsDTO getOrderStatistics(String startDate, String endDate);

    /**
     * 获取订单状态字典
     */
    List<DictDTO> getStatusDict();

    /**
     * 获取支付状态字典
     */
    List<DictDTO> getPayStatusDict();

    /**
     * 获取支付方式字典
     */
    List<DictDTO> getPayMethodDict();
}
