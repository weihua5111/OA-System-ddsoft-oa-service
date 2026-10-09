package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvAccessLog;
import org.flowengine.reservation.infrastructure.persistence.FeRsvAccessLogPO;

/**
 * 20261009-chenweihua
 * FeRsvAccessLog 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvAccessLogConverter {

    private FeRsvAccessLogConverter() {
    }

    public static FeRsvAccessLog toDomain(FeRsvAccessLogPO po) {
        if (po == null) {
            return null;
        }
        FeRsvAccessLog entity = new FeRsvAccessLog();
        entity.setId(po.getId());
        entity.setCredentialId(po.getCredentialId());
        entity.setOrderId(po.getOrderId());
        entity.setVerifyMode(po.getVerifyMode());
        entity.setGateId(po.getGateId());
        entity.setApplicantId(po.getApplicantId());
        entity.setApplicantType(po.getApplicantType());
        entity.setResult(po.getResult());
        entity.setReason(po.getReason());
        entity.setVerifyTime(po.getVerifyTime());
        entity.setDeviceIp(po.getDeviceIp());
        return entity;
    }

    public static FeRsvAccessLogPO toPO(FeRsvAccessLog entity) {
        if (entity == null) {
            return null;
        }
        FeRsvAccessLogPO po = new FeRsvAccessLogPO();
        po.setId(entity.getId());
        po.setCredentialId(entity.getCredentialId());
        po.setOrderId(entity.getOrderId());
        po.setVerifyMode(entity.getVerifyMode());
        po.setGateId(entity.getGateId());
        po.setApplicantId(entity.getApplicantId());
        po.setApplicantType(entity.getApplicantType());
        po.setResult(entity.getResult());
        po.setReason(entity.getReason());
        po.setVerifyTime(entity.getVerifyTime());
        po.setDeviceIp(entity.getDeviceIp());
        return po;
    }
}
