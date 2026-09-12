package org.flowengine.application.im.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.entity.ImMessageAuditLog;
import org.flowengine.im.infrastructure.mapper.ImMessageAuditLogMapper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;

/**
 * IM消息审计日志服务
 * <p>
 * 功能：
 * 1. 记录所有消息操作（发送、撤回、删除、已读）
 * 2. 异步记录，不影响主流程性能
 * 3. 支持审计查询
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageAuditLogService {

    private final ImMessageAuditLogMapper auditLogMapper;

    /**
     * 异步记录审计日志
     */
    @Async("imPushExecutor")
    public void logMessageOperation(ImMessageAuditLog auditLog) {
        try {
            if (auditLog.getOperationTime() == null) {
                auditLog.setOperationTime(LocalDateTime.now());
            }

            auditLogMapper.insert(auditLog);
            log.debug("[AuditLog] 记录消息审计日志: operation={}, msgId={}", auditLog.getOperation(), auditLog.getMsgId());
        } catch (Exception e) {
            log.error("[AuditLog] 记录消息审计日志失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 记录消息发送
     */
    public void logMessageSend(String msgId, String clientMsgId, String sessionId,
                               String fromUserId, String fromUsername, String toUserId, String toUsername,
                               String content, String contentType, String chatType) {
        ImMessageAuditLog auditLog = new ImMessageAuditLog();
        auditLog.setOperation("SEND");
        auditLog.setMsgId(msgId);
        auditLog.setClientMsgId(clientMsgId);
        auditLog.setSessionId(sessionId);
        auditLog.setFromUserId(fromUserId);
        auditLog.setFromUsername(fromUsername);
        auditLog.setToUserId(toUserId);
        auditLog.setToUsername(toUsername);
        auditLog.setContent(content);
        auditLog.setContentType(contentType);
        auditLog.setChatType(chatType);
        auditLog.setStatus("SUCCESS");

        // 在同步方法中获取请求信息
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            auditLog.setIpAddress(getClientIpAddress(request));
            auditLog.setUserAgent(request.getHeader("User-Agent"));
        }

        logMessageOperation(auditLog);
    }

    /**
     * 记录消息撤回
     */
    public void logMessageWithdraw(String msgId, String sessionId, String fromUserId, String fromUsername) {
        ImMessageAuditLog auditLog = new ImMessageAuditLog();
        auditLog.setOperation("WITHDRAW");
        auditLog.setMsgId(msgId);
        auditLog.setSessionId(sessionId);
        auditLog.setFromUserId(fromUserId);
        auditLog.setFromUsername(fromUsername);
        auditLog.setStatus("SUCCESS");

        // 在同步方法中获取请求信息
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            auditLog.setIpAddress(getClientIpAddress(request));
            auditLog.setUserAgent(request.getHeader("User-Agent"));
        }

        logMessageOperation(auditLog);
    }

    /**
     * 记录消息删除
     */
    public void logMessageDelete(String msgId, String sessionId, String fromUserId, String fromUsername) {
        ImMessageAuditLog auditLog = new ImMessageAuditLog();
        auditLog.setOperation("DELETE");
        auditLog.setMsgId(msgId);
        auditLog.setSessionId(sessionId);
        auditLog.setFromUserId(fromUserId);
        auditLog.setFromUsername(fromUsername);
        auditLog.setStatus("SUCCESS");

        // 在同步方法中获取请求信息
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            auditLog.setIpAddress(getClientIpAddress(request));
            auditLog.setUserAgent(request.getHeader("User-Agent"));
        }

        logMessageOperation(auditLog);
    }

    /**
     * 记录消息已读
     */
    public void logMessageRead(String msgId, String sessionId, String fromUserId, String fromUsername,
                              String toUserId, String toUsername) {
        ImMessageAuditLog auditLog = new ImMessageAuditLog();
        auditLog.setOperation("READ");
        auditLog.setMsgId(msgId);
        auditLog.setSessionId(sessionId);
        auditLog.setFromUserId(fromUserId);
        auditLog.setFromUsername(fromUsername);
        auditLog.setToUserId(toUserId);
        auditLog.setToUsername(toUsername);
        auditLog.setStatus("SUCCESS");

        // 在同步方法中获取请求信息
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            auditLog.setIpAddress(getClientIpAddress(request));
            auditLog.setUserAgent(request.getHeader("User-Agent"));
        }

        logMessageOperation(auditLog);
    }

    /**
     * 查询审计日志
     */
    public java.util.List<ImMessageAuditLog> queryAuditLogs(String fromUserId, String toUserId,
                                                            String operation, LocalDateTime startTime,
                                                            LocalDateTime endTime, int limit) {
        LambdaQueryWrapper<ImMessageAuditLog> wrapper = new LambdaQueryWrapper<>();

        if (fromUserId != null && !fromUserId.isBlank()) {
            wrapper.eq(ImMessageAuditLog::getFromUserId, fromUserId);
        }
        if (toUserId != null && !toUserId.isBlank()) {
            wrapper.eq(ImMessageAuditLog::getToUserId, toUserId);
        }
        if (operation != null && !operation.isBlank()) {
            wrapper.eq(ImMessageAuditLog::getOperation, operation);
        }
        if (startTime != null) {
            wrapper.ge(ImMessageAuditLog::getOperationTime, startTime);
        }
        if (endTime != null) {
            wrapper.le(ImMessageAuditLog::getOperationTime, endTime);
        }

        wrapper.orderByDesc(ImMessageAuditLog::getOperationTime);
        wrapper.last("LIMIT " + Math.min(limit, 1000));

        return auditLogMapper.selectList(wrapper);
    }

    /**
     * 获取客户端IP地址
     */
    private String getClientIpAddress(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 处理多个IP的情况（X-Forwarded-For可能包含多个IP）
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
