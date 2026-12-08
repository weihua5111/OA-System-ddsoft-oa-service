package org.flowengine.im.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImMessageAuditLog;
import org.flowengine.im.domain.repository.ImMessageAuditLogStorePort;
import org.flowengine.im.infrastructure.mapper.ImMessageAuditLogMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 审计日志端口适配器，Wrapper 的构造留在 infrastructure。 */
@Repository
@RequiredArgsConstructor
public class ImMessageAuditLogStorePortAdapter implements ImMessageAuditLogStorePort {
    private final ImMessageAuditLogMapper mapper;

    @Override public int insert(ImMessageAuditLog auditLog) { return mapper.insert(auditLog); }
    @Override public List<ImMessageAuditLog> query(String fromUserId, String toUserId, String operation,
                                                   LocalDateTime startTime, LocalDateTime endTime, int limit) {
        LambdaQueryWrapper<ImMessageAuditLog> wrapper = new LambdaQueryWrapper<>();
        if (fromUserId != null && !fromUserId.isBlank()) wrapper.eq(ImMessageAuditLog::getFromUserId, fromUserId);
        if (toUserId != null && !toUserId.isBlank()) wrapper.eq(ImMessageAuditLog::getToUserId, toUserId);
        if (operation != null && !operation.isBlank()) wrapper.eq(ImMessageAuditLog::getOperation, operation);
        if (startTime != null) wrapper.ge(ImMessageAuditLog::getOperationTime, startTime);
        if (endTime != null) wrapper.le(ImMessageAuditLog::getOperationTime, endTime);
        wrapper.orderByDesc(ImMessageAuditLog::getOperationTime);
        wrapper.last("LIMIT " + Math.min(limit, 1000));
        return mapper.selectList(wrapper);
    }
}
