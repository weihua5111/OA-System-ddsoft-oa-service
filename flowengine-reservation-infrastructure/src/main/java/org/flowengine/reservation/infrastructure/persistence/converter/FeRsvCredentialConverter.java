package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvCredential;
import org.flowengine.reservation.infrastructure.persistence.FeRsvCredentialPO;

/**
 * 20261009-chenweihua
 * FeRsvCredential 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvCredentialConverter {

    private FeRsvCredentialConverter() {
    }

    public static FeRsvCredential toDomain(FeRsvCredentialPO po) {
        if (po == null) {
            return null;
        }
        FeRsvCredential entity = new FeRsvCredential();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setCredentialType(po.getCredentialType());
        entity.setToken(po.getToken());
        entity.setDynamicToken(po.getDynamicToken());
        entity.setQrUrl(po.getQrUrl());
        entity.setQrMode(po.getQrMode());
        entity.setQrPayload(po.getQrPayload());
        entity.setQrImageUrl(po.getQrImageUrl());
        entity.setDynamicRefreshSec(po.getDynamicRefreshSec());
        entity.setQrExpireAt(po.getQrExpireAt());
        entity.setValidFrom(po.getValidFrom());
        entity.setValidTo(po.getValidTo());
        entity.setZones(po.getZones());
        entity.setBindGateId(po.getBindGateId());
        entity.setConsumeMode(po.getConsumeMode());
        entity.setSingleUse(po.getSingleUse());
        entity.setStatus(po.getStatus());
        entity.setIssuerId(po.getIssuerId());
        entity.setUsedTime(po.getUsedTime());
        entity.setUsedGateId(po.getUsedGateId());
        entity.setRevokeReason(po.getRevokeReason());
        entity.setExtRef(po.getExtRef());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvCredentialPO toPO(FeRsvCredential entity) {
        if (entity == null) {
            return null;
        }
        FeRsvCredentialPO po = new FeRsvCredentialPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setCredentialType(entity.getCredentialType());
        po.setToken(entity.getToken());
        po.setDynamicToken(entity.getDynamicToken());
        po.setQrUrl(entity.getQrUrl());
        po.setQrMode(entity.getQrMode());
        po.setQrPayload(entity.getQrPayload());
        po.setQrImageUrl(entity.getQrImageUrl());
        po.setDynamicRefreshSec(entity.getDynamicRefreshSec());
        po.setQrExpireAt(entity.getQrExpireAt());
        po.setValidFrom(entity.getValidFrom());
        po.setValidTo(entity.getValidTo());
        po.setZones(entity.getZones());
        po.setBindGateId(entity.getBindGateId());
        po.setConsumeMode(entity.getConsumeMode());
        po.setSingleUse(entity.getSingleUse());
        po.setStatus(entity.getStatus());
        po.setIssuerId(entity.getIssuerId());
        po.setUsedTime(entity.getUsedTime());
        po.setUsedGateId(entity.getUsedGateId());
        po.setRevokeReason(entity.getRevokeReason());
        po.setExtRef(entity.getExtRef());
        po.setVersion(entity.getVersion());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
