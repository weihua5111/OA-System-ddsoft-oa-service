package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.AuditOperationLog;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.OperationLogRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditOperationLogDO;
import org.flowengine.audit.infrastructure.mapper.AuditOperationLogMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 操作留痕仓储实现（只增不改）。 */
@Repository("auditoperationLogRepositoryImpl")
@RequiredArgsConstructor
public class OperationLogRepositoryImpl implements OperationLogRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditOperationLogMapper mapper;

    @Override
    public void insert(AuditOperationLog log) {
        AuditOperationLogDO row = new AuditOperationLogDO();
        BeanUtils.copyProperties(log, row);
        if (row.getCreatedAt() == null) {
            row.setCreatedAt(LocalDateTime.now());
        }
        mapper.insert(row);
    }

    @Override
    public PageData<AuditOperationLog> page(int pageNum, int pageSize) {
        int num = pageNum < 1 ? 1 : pageNum;
        int size = pageSize < 1 ? 20 : Math.min(pageSize, MAX_PAGE_SIZE);
        Page<AuditOperationLogDO> page = mapper.selectPage(new Page<>(num, size),
                Wrappers.<AuditOperationLogDO>lambdaQuery().orderByDesc(AuditOperationLogDO::getCreatedAt));
        List<AuditOperationLog> rows = page.getRecords().stream().map(OperationLogRepositoryImpl::toEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public List<AuditOperationLog> listRecent(int limit) {
        int size = Math.max(1, Math.min(limit, MAX_PAGE_SIZE));
        Page<AuditOperationLogDO> page = mapper.selectPage(new Page<>(1, size, false),
                Wrappers.<AuditOperationLogDO>lambdaQuery().orderByDesc(AuditOperationLogDO::getCreatedAt));
        return page.getRecords().stream().map(OperationLogRepositoryImpl::toEntity).toList();
    }

    private static AuditOperationLog toEntity(AuditOperationLogDO row) {
        AuditOperationLog entity = new AuditOperationLog();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}