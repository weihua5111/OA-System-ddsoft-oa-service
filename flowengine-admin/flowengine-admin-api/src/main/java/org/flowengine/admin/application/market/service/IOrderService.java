package org.flowengine.admin.application.market.service;

import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.vo.OrderDetailVO;
import org.flowengine.admin.application.market.vo.OrderStatisticsVO;
import org.flowengine.common.result.PageResult;
import org.flowengine.admin.domain.model.market.entity.OrderEntity;

import java.util.List;

/**
 * 订单管理服务接口
 *
 * @author ChenWeihua
 */
public interface IOrderService {

    PageResult<OrderEntity> page(OrderPageDTO dto);

    OrderDetailVO getById(Long id);

    boolean pay(Long id, OrderPayDTO dto);

    boolean refund(Long id, OrderRefundDTO dto);

    boolean close(Long id);

    boolean writeoff(Long id);

    boolean ship(Long id, OrderShipDTO dto);

    OrderStatisticsVO getStatistics(OrderPageDTO query);

    List<OrderEntity> export(OrderPageDTO query);
}