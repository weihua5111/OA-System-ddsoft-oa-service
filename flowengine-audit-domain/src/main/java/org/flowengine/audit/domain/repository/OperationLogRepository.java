package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.AuditOperationLog;
import org.flowengine.audit.domain.model.query.PageData;

import java.util.List;

/**
 * 操作留痕仓储端口。
 */
public interface OperationLogRepository {

    void insert(AuditOperationLog log);

    PageData<AuditOperationLog> page(int pageNum, int pageSize);

    List<AuditOperationLog> listRecent(int limit);
}