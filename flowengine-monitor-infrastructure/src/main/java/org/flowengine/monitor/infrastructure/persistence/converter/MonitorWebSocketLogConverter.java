package org.flowengine.monitor.infrastructure.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog;
import org.flowengine.monitor.infrastructure.persistence.po.MonitorWebSocketLogPO;

/** MonitorWebSocketLog 领域聚合 ↔ 持久化对象转换器（M4 monitor 批：字段集差分=0，含 markConnected 写入的 ONLINE 口径全字段搬运）。 */
public final class MonitorWebSocketLogConverter {

    private MonitorWebSocketLogConverter() {
    }

    public static MonitorWebSocketLog toDomain(MonitorWebSocketLogPO po) {
        if (po == null) {
            return null;
        }
        MonitorWebSocketLog entity = new MonitorWebSocketLog();
        entity.setId(po.getId());
        entity.setSessionId(po.getSessionId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setDeptName(po.getDeptName());
        entity.setIpAddress(po.getIpAddress());
        entity.setLocation(po.getLocation());
        entity.setBrowser(po.getBrowser());
        entity.setOs(po.getOs());
        entity.setDeviceType(po.getDeviceType());
        entity.setClientKey(po.getClientKey());
        entity.setConnectionType(po.getConnectionType());
        entity.setConnectTime(po.getConnectTime());
        entity.setDisconnectTime(po.getDisconnectTime());
        entity.setDurationSeconds(po.getDurationSeconds());
        entity.setDisconnectReason(po.getDisconnectReason());
        entity.setStatus(po.getStatus());
        entity.setTenantId(po.getTenantId());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static MonitorWebSocketLogPO toPO(MonitorWebSocketLog entity) {
        if (entity == null) {
            return null;
        }
        MonitorWebSocketLogPO po = new MonitorWebSocketLogPO();
        po.setId(entity.getId());
        po.setSessionId(entity.getSessionId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setDeptName(entity.getDeptName());
        po.setIpAddress(entity.getIpAddress());
        po.setLocation(entity.getLocation());
        po.setBrowser(entity.getBrowser());
        po.setOs(entity.getOs());
        po.setDeviceType(entity.getDeviceType());
        po.setClientKey(entity.getClientKey());
        po.setConnectionType(entity.getConnectionType());
        po.setConnectTime(entity.getConnectTime());
        po.setDisconnectTime(entity.getDisconnectTime());
        po.setDurationSeconds(entity.getDurationSeconds());
        po.setDisconnectReason(entity.getDisconnectReason());
        po.setStatus(entity.getStatus());
        po.setTenantId(entity.getTenantId());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    /** 落库回填：AUTO 主键回填与填充策略原先直接作用于实体实例，重挂钩 PO 后逐字段回填保持「insert 后即读」语义。 */
    public static void copyBackToDomain(MonitorWebSocketLogPO po, MonitorWebSocketLog entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setSessionId(po.getSessionId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setDeptName(po.getDeptName());
        entity.setIpAddress(po.getIpAddress());
        entity.setLocation(po.getLocation());
        entity.setBrowser(po.getBrowser());
        entity.setOs(po.getOs());
        entity.setDeviceType(po.getDeviceType());
        entity.setClientKey(po.getClientKey());
        entity.setConnectionType(po.getConnectionType());
        entity.setConnectTime(po.getConnectTime());
        entity.setDisconnectTime(po.getDisconnectTime());
        entity.setDurationSeconds(po.getDurationSeconds());
        entity.setDisconnectReason(po.getDisconnectReason());
        entity.setStatus(po.getStatus());
        entity.setTenantId(po.getTenantId());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
    }

    /** 列表转换保持可变 ArrayList，null 列表返回空列表。 */
    public static List<MonitorWebSocketLog> toDomainList(List<MonitorWebSocketLogPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(MonitorWebSocketLogConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
