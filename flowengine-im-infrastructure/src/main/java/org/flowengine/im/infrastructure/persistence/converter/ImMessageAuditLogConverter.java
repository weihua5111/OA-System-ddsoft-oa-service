package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.entity.ImMessageAuditLog;
import org.flowengine.im.infrastructure.persistence.po.ImMessageAuditLogPO;

/**
 * ImMessageAuditLog 领域实体 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0）。
 */
public final class ImMessageAuditLogConverter {

    private ImMessageAuditLogConverter() {
    }

    public static ImMessageAuditLog toDomain(ImMessageAuditLogPO po) {
        if (po == null) {
            return null;
        }
        ImMessageAuditLog domain = new ImMessageAuditLog();
        domain.setId(po.getId());
        domain.setOperation(po.getOperation());
        domain.setMsgId(po.getMsgId());
        domain.setClientMsgId(po.getClientMsgId());
        domain.setSessionId(po.getSessionId());
        domain.setFromUserId(po.getFromUserId());
        domain.setFromUsername(po.getFromUsername());
        domain.setToUserId(po.getToUserId());
        domain.setToUsername(po.getToUsername());
        domain.setContent(po.getContent());
        domain.setContentType(po.getContentType());
        domain.setChatType(po.getChatType());
        domain.setOperationTime(po.getOperationTime());
        domain.setIpAddress(po.getIpAddress());
        domain.setUserAgent(po.getUserAgent());
        domain.setStatus(po.getStatus());
        domain.setErrorMessage(po.getErrorMessage());
        domain.setExtraData(po.getExtraData());
        return domain;
    }

    public static ImMessageAuditLogPO toPO(ImMessageAuditLog domain) {
        if (domain == null) {
            return null;
        }
        ImMessageAuditLogPO po = new ImMessageAuditLogPO();
        po.setId(domain.getId());
        po.setOperation(domain.getOperation());
        po.setMsgId(domain.getMsgId());
        po.setClientMsgId(domain.getClientMsgId());
        po.setSessionId(domain.getSessionId());
        po.setFromUserId(domain.getFromUserId());
        po.setFromUsername(domain.getFromUsername());
        po.setToUserId(domain.getToUserId());
        po.setToUsername(domain.getToUsername());
        po.setContent(domain.getContent());
        po.setContentType(domain.getContentType());
        po.setChatType(domain.getChatType());
        po.setOperationTime(domain.getOperationTime());
        po.setIpAddress(domain.getIpAddress());
        po.setUserAgent(domain.getUserAgent());
        po.setStatus(domain.getStatus());
        po.setErrorMessage(domain.getErrorMessage());
        po.setExtraData(domain.getExtraData());
        return po;
    }
}
