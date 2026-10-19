package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductOrderBo;
import org.flowengine.market.admin.domain.entity.OaProductOrder;
import org.flowengine.market.admin.domain.vo.OaProductOrderStatisticsVo;
import org.flowengine.market.admin.domain.vo.OaProductOrderVo;
import org.flowengine.market.admin.mapper.OaProductOrderMapper;
import org.flowengine.market.admin.service.IOaProductOrderService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.util.*;

/**
 * 产品订单 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductOrderServiceImpl implements IOaProductOrderService {

    private final OaProductOrderMapper orderMapper;

    @Override
    public IPage<OaProductOrder> queryPageList(OaProductOrderBo bo) {
        LambdaQueryWrapper<OaProductOrder> wrapper = buildQueryWrapper(bo);
        wrapper.orderByDesc(OaProductOrder::getCreateTime);
        Page<OaProductOrder> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return orderMapper.selectPage(page, wrapper);
    }

    @Override
    public List<OaProductOrder> queryList(OaProductOrderBo bo) {
        LambdaQueryWrapper<OaProductOrder> wrapper = buildQueryWrapper(bo);
        wrapper.orderByDesc(OaProductOrder::getCreateTime);
        return orderMapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<OaProductOrder> buildQueryWrapper(OaProductOrderBo bo) {
        LambdaQueryWrapper<OaProductOrder> wrapper = new LambdaQueryWrapper<>();
        if (bo.getOrderNo() != null && !bo.getOrderNo().isBlank()) {
            wrapper.eq(OaProductOrder::getOrderNo, bo.getOrderNo());
        }
        if (bo.getProductName() != null && !bo.getProductName().isBlank()) {
            wrapper.like(OaProductOrder::getProductName, bo.getProductName());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProductOrder::getStatus, bo.getStatus());
        }
        if (bo.getPayType() != null) {
            wrapper.eq(OaProductOrder::getPayType, bo.getPayType());
        }
        if (bo.getCategoryId() != null) {
            wrapper.eq(OaProductOrder::getCategoryId, bo.getCategoryId());
        }
        if (bo.getCreateById() != null) {
            wrapper.eq(OaProductOrder::getCreateById, bo.getCreateById());
        }
        if (bo.getStartTime() != null && !bo.getStartTime().isBlank()) {
            wrapper.ge(OaProductOrder::getCreateTime, bo.getStartTime());
        }
        if (bo.getEndTime() != null && !bo.getEndTime().isBlank()) {
            wrapper.le(OaProductOrder::getCreateTime, bo.getEndTime());
        }
        return wrapper;
    }

    @Override
    public OaProductOrder getById(String id) {
        return orderMapper.selectById(id);
    }

    @Override
    public OaProductOrderVo getVoById(String id) {
        OaProductOrder order = orderMapper.selectById(id);
        if (order == null) {
            return null;
        }
        OaProductOrderVo vo = new OaProductOrderVo();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setProductId(order.getProductId());
        vo.setProductName(order.getProductName());
        vo.setPriceId(order.getPriceId());
        vo.setPriceName(order.getPriceName());
        vo.setSpecifications(order.getSpecifications());
        vo.setSpecificationsContent(order.getSpecificationsContent());
        vo.setPayOrder(order.getPayOrder());
        vo.setNumber(order.getNumber());
        vo.setAmountMoney(order.getAmountMoney());
        vo.setRemark(order.getRemark());
        vo.setStatus(order.getStatus());
        vo.setStatusName(getStatusName(order.getStatus()));
        vo.setPayType(order.getPayType());
        vo.setPayTypeName(getPayTypeName(order.getPayType()));
        vo.setPayTime(order.getPayTime());
        vo.setVersionId(order.getVersionId());
        vo.setVersionName(order.getVersionName());
        vo.setIllustrate(order.getIllustrate());
        vo.setFilePath(order.getFilePath());
        vo.setDirectPurchase(order.getDirectPurchase());
        vo.setCategoryId(order.getCategoryId());
        vo.setCreateBy(order.getCreateBy());
        vo.setCreateById(order.getCreateById());
        vo.setCreateTime(order.getCreateTime());
        vo.setUpdateBy(order.getUpdateBy());
        vo.setUpdateTime(order.getUpdateTime());
        return vo;
    }

    @Override
    public Boolean insert(OaProductOrderBo bo) {
        OaProductOrder entity = new OaProductOrder();
        entity.setOrderNo(generateOrderNo());
        entity.setProductId(bo.getProductId());
        entity.setProductName(bo.getProductName());
        entity.setPriceId(bo.getPriceId());
        entity.setPriceName(bo.getPriceName());
        entity.setSpecifications(bo.getSpecifications());
        entity.setSpecificationsContent(bo.getSpecificationsContent());
        entity.setNumber(bo.getNumber() != null ? bo.getNumber() : 1);
        entity.setAmountMoney(bo.getAmountMoney());
        entity.setRemark(bo.getRemark());
        entity.setStatus(0);
        entity.setPayType(bo.getPayType());
        entity.setVersionId(bo.getVersionId());
        entity.setVersionName(bo.getVersionName());
        entity.setIllustrate(bo.getIllustrate());
        entity.setFilePath(bo.getFilePath());
        entity.setDirectPurchase(bo.getDirectPurchase() != null ? bo.getDirectPurchase() : 1);
        entity.setCategoryId(bo.getCategoryId());
        entity.setCreateBy(getUsername());
        entity.setCreateById(getUserId());
        return orderMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(OaProductOrderBo bo) {
        OaProductOrder entity = orderMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setProductId(bo.getProductId());
        entity.setProductName(bo.getProductName());
        entity.setPriceId(bo.getPriceId());
        entity.setPriceName(bo.getPriceName());
        entity.setSpecifications(bo.getSpecifications());
        entity.setSpecificationsContent(bo.getSpecificationsContent());
        entity.setNumber(bo.getNumber());
        entity.setAmountMoney(bo.getAmountMoney());
        entity.setRemark(bo.getRemark());
        entity.setStatus(bo.getStatus());
        entity.setPayType(bo.getPayType());
        entity.setVersionId(bo.getVersionId());
        entity.setVersionName(bo.getVersionName());
        entity.setIllustrate(bo.getIllustrate());
        entity.setFilePath(bo.getFilePath());
        entity.setDirectPurchase(bo.getDirectPurchase());
        entity.setCategoryId(bo.getCategoryId());
        entity.setUpdateBy(getUsername());
        return orderMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return orderMapper.deleteById(id) > 0;
    }

    @Override
    public Boolean requestRefund(String id, String illustrate) {
        OaProductOrder entity = orderMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIllustrate(illustrate);
        entity.setStatus(3);
        entity.setUpdateBy(getUsername());
        return orderMapper.updateById(entity) > 0;
    }

    @Override
    public IPage<OaProductOrder> queryPurchasedPageList(OaProductOrderBo bo) {
        LambdaQueryWrapper<OaProductOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaProductOrder::getCreateById, getUserId());
        wrapper.eq(OaProductOrder::getStatus, 1);
        wrapper.orderByDesc(OaProductOrder::getCreateTime);
        Page<OaProductOrder> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return orderMapper.selectPage(page, wrapper);
    }

    @Override
    public OaProductOrderStatisticsVo getStatistics(OaProductOrderBo bo) {
        LambdaQueryWrapper<OaProductOrder> wrapper = buildQueryWrapper(bo);
        
        OaProductOrderStatisticsVo statistics = new OaProductOrderStatisticsVo();
        
        wrapper.eq(OaProductOrder::getStatus, 0);
        statistics.setPendingPayment(orderMapper.selectCount(wrapper));
        
        wrapper = buildQueryWrapper(bo);
        wrapper.eq(OaProductOrder::getStatus, 1);
        statistics.setPaid(orderMapper.selectCount(wrapper));
        
        wrapper = buildQueryWrapper(bo);
        wrapper.eq(OaProductOrder::getStatus, 2);
        statistics.setCompleted(orderMapper.selectCount(wrapper));
        
        wrapper = buildQueryWrapper(bo);
        wrapper.eq(OaProductOrder::getStatus, 3);
        statistics.setRefunded(orderMapper.selectCount(wrapper));
        
        wrapper = buildQueryWrapper(bo);
        statistics.setTotalOrders(orderMapper.selectCount(wrapper));
        
        statistics.setTotalAmount(BigDecimal.ZERO);
        statistics.setPaidAmount(BigDecimal.ZERO);
        statistics.setRefundAmount(BigDecimal.ZERO);
        
        return statistics;
    }

    @Override
    public Map<String, Object> directPay(OaProductOrderBo bo) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "支付接口待实现");
        return result;
    }

    @Override
    public Map<String, Object> shoppingCartPay(String orderIds, Integer payType) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "购物车支付接口待实现");
        return result;
    }

    /** 20261019-安全整改（L-7 同类问题的遗漏项）：订单号属业务标识，随机源须为密码学安全。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    private String generateOrderNo() {
        // 20261019-安全整改：原用 new Random()（线性同余发生器），与本项目 L-7 口径不一致。
        // 输出形状不变：'ORD' + 毫秒时间戳 + 4 位数字。
        return "ORD" + System.currentTimeMillis() + String.format("%04d", ID_RANDOM.nextInt(10000));
    }

    private String getStatusName(Integer status) {
        if (status == null) return "";
        return switch (status) {
            case 0 -> "待支付";
            case 1 -> "已支付";
            case 2 -> "已完成";
            case 3 -> "已退款";
            case 4 -> "已取消";
            default -> "未知";
        };
    }

    private String getPayTypeName(Integer payType) {
        if (payType == null) return "";
        return switch (payType) {
            case 0 -> "微信支付";
            case 1 -> "支付宝";
            case 2 -> "线下支付";
            default -> "未知";
        };
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }

    private String getUserId() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "0";
        }
    }
}
