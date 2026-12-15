package org.flowengine.im.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImMessageAuditLog;
import org.flowengine.im.domain.repository.ImMessageAuditLogStorePort;
import org.flowengine.im.infrastructure.mapper.ImMessageAuditLogMapper;
import org.flowengine.im.infrastructure.persistence.converter.ImMessageAuditLogConverter;
import org.flowengine.im.infrastructure.persistence.po.ImMessageAuditLogPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/** 审计日志端口适配器，Wrapper 的构造留在 infrastructure。 */
@Repository
@RequiredArgsConstructor
public class ImMessageAuditLogStorePortAdapter implements ImMessageAuditLogStorePort {
    private final ImMessageAuditLogMapper mapper;

    @Override public int insert(ImMessageAuditLog auditLog) {
        // M4 im I1：经 PO 出入并回写 AUTO 主键（与剥离前实体直挂 Mapper 时同口径）
        ImMessageAuditLogPO po = ImMessageAuditLogConverter.toPO(auditLog);
        int rows = mapper.insert(po);
        auditLog.setId(po.getId());
        return rows;
    }
    @Override public List<ImMessageAuditLog> query(String fromUserId, String toUserId, String operation,
                                                   LocalDateTime startTime, LocalDateTime endTime, int limit) {
        LambdaQueryWrapper<ImMessageAuditLogPO> wrapper = new LambdaQueryWrapper<>();
        if (fromUserId != null && !fromUserId.isBlank()) wrapper.eq(ImMessageAuditLogPO::getFromUserId, fromUserId);
        if (toUserId != null && !toUserId.isBlank()) wrapper.eq(ImMessageAuditLogPO::getToUserId, toUserId);
        if (operation != null && !operation.isBlank()) wrapper.eq(ImMessageAuditLogPO::getOperation, operation);
        if (startTime != null) wrapper.ge(ImMessageAuditLogPO::getOperationTime, startTime);
        if (endTime != null) wrapper.le(ImMessageAuditLogPO::getOperationTime, endTime);
        wrapper.orderByDesc(ImMessageAuditLogPO::getOperationTime);
        wrapper.last("LIMIT " + Math.min(limit, 1000));
        return mapper.selectList(wrapper).stream()
                .map(ImMessageAuditLogConverter::toDomain)
                .collect(Collectors.toList());
    }
}
