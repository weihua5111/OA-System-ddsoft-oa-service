package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductOrderBo;
import org.flowengine.market.admin.domain.entity.OaProductOrder;
import org.flowengine.market.admin.domain.vo.OaProductOrderStatisticsVo;
import org.flowengine.market.admin.domain.vo.OaProductOrderVo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 产品订单 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductOrderService {

    /**
     * 分页查询订单列表
     */
    IPage<OaProductOrder> queryPageList(OaProductOrderBo bo);

    /**
     * 查询所有订单列表
     */
    List<OaProductOrder> queryList(OaProductOrderBo bo);

    /**
     * 获取订单详情
     */
    OaProductOrder getById(String id);

    /**
     * 获取订单详情VO
     */
    OaProductOrderVo getVoById(String id);

    /**
     * 新增订单(加入购物车)
     */
    Boolean insert(OaProductOrderBo bo);

    /**
     * 修改订单
     */
    Boolean update(OaProductOrderBo bo);

    /**
     * 删除订单
     */
    Boolean deleteById(String id);

    /**
     * 申请退款
     */
    Boolean requestRefund(String id, String illustrate);

    /**
     * 获取已购产品列表
     */
    IPage<OaProductOrder> queryPurchasedPageList(OaProductOrderBo bo);

    /**
     * 获取订单统计
     */
    OaProductOrderStatisticsVo getStatistics(OaProductOrderBo bo);

    /**
     * 直接支付
     */
    Map<String, Object> directPay(OaProductOrderBo bo);

    /**
     * 购物车支付
     */
    Map<String, Object> shoppingCartPay(String orderIds, Integer payType);
}
