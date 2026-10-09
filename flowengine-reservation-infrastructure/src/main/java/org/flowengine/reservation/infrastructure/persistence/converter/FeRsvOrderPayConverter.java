package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderPay;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderPayPO;

/**
 * 20261009-chenweihua
 * FeRsvOrderPay 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderPayConverter {

    private FeRsvOrderPayConverter() {
    }

    public static FeRsvOrderPay toDomain(FeRsvOrderPayPO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderPay entity = new FeRsvOrderPay();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setOrderNo(po.getOrderNo());
        entity.setAmount(po.getAmount());
        entity.setDirection(po.getDirection());
        entity.setPayChannel(po.getPayChannel());
        entity.setTradeNo(po.getTradeNo());
        entity.setRefundRule(po.getRefundRule());
        entity.setRefundFee(po.getRefundFee());
        entity.setStatus(po.getStatus());
        entity.setOperatorUserId(po.getOperatorUserId());
        entity.setPaidTime(po.getPaidTime());
        entity.setRefundTime(po.getRefundTime());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvOrderPayPO toPO(FeRsvOrderPay entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderPayPO po = new FeRsvOrderPayPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setOrderNo(entity.getOrderNo());
        po.setAmount(entity.getAmount());
        po.setDirection(entity.getDirection());
        po.setPayChannel(entity.getPayChannel());
        po.setTradeNo(entity.getTradeNo());
        po.setRefundRule(entity.getRefundRule());
        po.setRefundFee(entity.getRefundFee());
        po.setStatus(entity.getStatus());
        po.setOperatorUserId(entity.getOperatorUserId());
        po.setPaidTime(entity.getPaidTime());
        po.setRefundTime(entity.getRefundTime());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
