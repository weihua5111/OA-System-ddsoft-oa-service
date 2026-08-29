package org.flowengine.application.oa.market.service.impl;

import org.flowengine.domain.po.oaproject.market.FeMarketProductOrderPO;
import org.flowengine.domain.repository.oaproject.market.MarketOrderRepository;
import org.flowengine.application.oa.market.dto.OrderCreateDTO;
import org.flowengine.application.oa.market.dto.OrderListResp;
import org.flowengine.application.oa.market.dto.OrderQueryDTO;
import org.flowengine.application.oa.market.dto.OrderVO;
import org.flowengine.application.oa.market.service.MarketOrderAppService;
import org.flowengine.common.core.exception.ServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 市场订单应用服务实现
 *
 * @author 陈伟华
 */
@Service
public class MarketOrderAppServiceImpl implements MarketOrderAppService {

    private static final Logger log = LoggerFactory.getLogger(MarketOrderAppServiceImpl.class);
    private final MarketOrderRepository orderRepository;

    public MarketOrderAppServiceImpl(MarketOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public OrderListResp listOrders(OrderQueryDTO query) {
        log.info("查询订单列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        OrderListResp resp = new OrderListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());

        List<FeMarketProductOrderPO> allList = orderRepository.selectOrderList();
        long total = allList.size();
        int fromIndex = (query.getPageNo() - 1) * query.getPageSize();
        int toIndex = Math.min(fromIndex + query.getPageSize(), allList.size());
        List<FeMarketProductOrderPO> pageList = fromIndex < allList.size() ? allList.subList(fromIndex, toIndex) : new ArrayList<>();

        resp.setTotal(total);
        resp.setList(convertOrderList(pageList));
        return resp;
    }

    @Override
    public OrderVO getOrderDetail(Long id) {
        log.info("获取订单详情: id={}", id);
        FeMarketProductOrderPO po = orderRepository.selectOrderById(id);
        if (po == null) {
            log.warn("订单不存在: id={}", id);
            return null;
        }
        return convertOrderVO(po);
    }

    @Override
    public Long createOrder(OrderCreateDTO dto, Long userId, String userName) {
        log.info("创建订单: productId={}, userId={}", dto.getProductId(), userId);

        FeMarketProductOrderPO po = new FeMarketProductOrderPO();
        po.setProductId(dto.getProductId());
        po.setUserId(userId);
        po.setAmount(dto.getAmount());
        po.setOrderStatus("0");

        orderRepository.insertOrder(po);
        return po.getOrderId();
    }

    @Override
    public void payOrder(Long orderId, Long userId, String userName) {
        log.info("支付订单: orderId={}, userId={}", orderId, userId);
        FeMarketProductOrderPO po = orderRepository.selectOrderById(orderId);
        if (po == null) {
            throw new ServiceException("订单不存在");
        }
        po.setOrderStatus("1");
        orderRepository.updateOrderById(po);
    }

    @Override
    public void cancelOrder(Long id, Long userId, String userName) {
        log.info("取消订单: id={}, userId={}", id, userId);
        FeMarketProductOrderPO po = orderRepository.selectOrderById(id);
        if (po == null) {
            throw new ServiceException("订单不存在");
        }
        po.setOrderStatus("3");
        orderRepository.updateOrderById(po);
    }

    private List<OrderVO> convertOrderList(List<FeMarketProductOrderPO> poList) {
        if (poList == null || poList.isEmpty()) {
            return new ArrayList<>();
        }
        List<OrderVO> result = new ArrayList<>();
        for (FeMarketProductOrderPO po : poList) {
            result.add(convertOrderVO(po));
        }
        return result;
    }

    private OrderVO convertOrderVO(FeMarketProductOrderPO po) {
        if (po == null) {
            return null;
        }
        OrderVO vo = new OrderVO();
        vo.setOrderId(po.getOrderId());
        vo.setProductId(po.getProductId());
        vo.setOrderAmount(po.getAmount());
        vo.setStatus(po.getOrderStatus());
        return vo;
    }
}
