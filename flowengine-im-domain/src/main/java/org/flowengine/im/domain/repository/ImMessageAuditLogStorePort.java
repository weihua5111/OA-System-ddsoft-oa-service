package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImMessageAuditLog;

import java.time.LocalDateTime;
import java.util.List;

/** 消息审计日志存储端口，查询条件固化为语义方法。 */
public interface ImMessageAuditLogStorePort {
    int insert(ImMessageAuditLog auditLog);
    List<ImMessageAuditLog> query(String fromUserId, String toUserId, String operation,
                                  LocalDateTime startTime, LocalDateTime endTime, int limit);
}
