package org.flowengine.audit.application.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.AuditOperationLog;
import org.flowengine.audit.domain.repository.OperationLogRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 写操作留痕：业务主键 + 动作 + 摘要 + 前后值 JSON，统一由应用服务在写成功后调用。
 */
@Component
@RequiredArgsConstructor
public class AuditOpLogger {

    private final OperationLogRepository operationLogRepository;

    private final ObjectMapper objectMapper;

    public void log(String module, String action, String bizId, String bizCode, String summary, Object detail, String operator) {
        AuditOperationLog entry = new AuditOperationLog();
        entry.setId(UUID.randomUUID().toString().replace("-", ""));
        entry.setModule(module);
        entry.setAction(action);
        entry.setBizId(bizId);
        entry.setBizCode(bizCode);
        entry.setSummary(summary);
        entry.setDetailJson(toJson(detail));
        entry.setOperator(operator == null || operator.isBlank() ? "system" : operator);
        entry.setOperatorName(entry.getOperator());
        entry.setCreatedAt(LocalDateTime.now());
        operationLogRepository.insert(entry);
    }

    private String toJson(Object detail) {
        if (detail == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(detail);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}