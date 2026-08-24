package org.flowengine.application.oa.market.service;

import org.flowengine.application.oa.market.dto.OrderCreateDTO;
import org.flowengine.application.oa.market.dto.OrderListResp;
import org.flowengine.application.oa.market.dto.OrderQueryDTO;
import org.flowengine.application.oa.market.dto.OrderVO;
import org.flowengine.application.oa.market.dto.OrderStatisticsVO;

import java.util.List;

/**
 * 市场订单应用服务接口
 *
 * @author 陈伟华
 */
public interface MarketOrderAppService {

    OrderListResp listOrders(OrderQueryDTO query);

    OrderVO getOrderDetail(Long id);

    Long createOrder(OrderCreateDTO dto, Long userId, String userName);

    void payOrder(Long orderId, Long userId, String userName);

    void cancelOrder(Long id, Long userId, String userName);
}
