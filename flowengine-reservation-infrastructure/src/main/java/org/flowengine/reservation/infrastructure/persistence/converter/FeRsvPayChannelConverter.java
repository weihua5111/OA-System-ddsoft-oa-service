package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvPayChannel;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPayChannelPO;

/**
 * 20261009-chenweihua
 * FeRsvPayChannel 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvPayChannelConverter {

    private FeRsvPayChannelConverter() {
    }

    public static FeRsvPayChannel toDomain(FeRsvPayChannelPO po) {
        if (po == null) {
            return null;
        }
        FeRsvPayChannel entity = new FeRsvPayChannel();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setChannel(po.getChannel());
        entity.setMerchantNo(po.getMerchantNo());
        entity.setAppId(po.getAppId());
        entity.setCertPath(po.getCertPath());
        entity.setPrivateKeyPath(po.getPrivateKeyPath());
        entity.setApiUrl(po.getApiUrl());
        entity.setNotifyUrl(po.getNotifyUrl());
        entity.setMinAmount(po.getMinAmount());
        entity.setFeeRate(po.getFeeRate());
        entity.setSettleAccount(po.getSettleAccount());
        entity.setRefundSupport(po.getRefundSupport());
        entity.setPriority(po.getPriority());
        entity.setSandbox(po.getSandbox());
        entity.setEnabled(po.getEnabled());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvPayChannelPO toPO(FeRsvPayChannel entity) {
        if (entity == null) {
            return null;
        }
        FeRsvPayChannelPO po = new FeRsvPayChannelPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setChannel(entity.getChannel());
        po.setMerchantNo(entity.getMerchantNo());
        po.setAppId(entity.getAppId());
        po.setCertPath(entity.getCertPath());
        po.setPrivateKeyPath(entity.getPrivateKeyPath());
        po.setApiUrl(entity.getApiUrl());
        po.setNotifyUrl(entity.getNotifyUrl());
        po.setMinAmount(entity.getMinAmount());
        po.setFeeRate(entity.getFeeRate());
        po.setSettleAccount(entity.getSettleAccount());
        po.setRefundSupport(entity.getRefundSupport());
        po.setPriority(entity.getPriority());
        po.setSandbox(entity.getSandbox());
        po.setEnabled(entity.getEnabled());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
