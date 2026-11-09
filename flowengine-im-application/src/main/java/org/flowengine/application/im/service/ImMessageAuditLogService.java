package org.flowengine.application.im.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.entity.ImMessageAuditLog;
import org.flowengine.im.infrastructure.mapper.ImMessageAuditLogMapper;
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
 * <p>
 * G1-1 修复：异步写库统一委托 {@link ImMessageAuditLogWriter}（独立 Bean 承载
 * {@code @Async}），避免同类自调用绕过 Spring 代理导致异步失效、审计写库
 * 异常反向拖垮发消息主流程。请求信息采集仍在同步线程内完成。
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageAuditLogService {

    private final ImMessageAuditLogMapper auditLogMapper;
    private final ImMessageAuditLogWriter auditLogWriter;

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
        fillRequestInfo(auditLog);

        auditLogWriter.write(auditLog);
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
        fillRequestInfo(auditLog);

        auditLogWriter.write(auditLog);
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
        fillRequestInfo(auditLog);

        auditLogWriter.write(auditLog);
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
        fillRequestInfo(auditLog);

        auditLogWriter.write(auditLog);
    }

    /**
     * 在同步线程内采集 request 级联信息（异步线程无法访问 RequestContextHolder）。
     */
    private void fillRequestInfo(ImMessageAuditLog auditLog) {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            try {
                HttpServletRequest request = attributes.getRequest();
                auditLog.setIpAddress(getClientIpAddress(request));
                auditLog.setUserAgent(request.getHeader("User-Agent"));
            } catch (Exception e) {
                log.debug("[AuditLog] 采集请求信息失败（不影响审计记录）: {}", e.getMessage());
            }
        }
    }

    /**
     * 20261109-chenweihua：记录群管理操作审计（复用消息审计表，operation 以 GROUP_ 前缀区分）。
     * <p>异步写库，失败不影响群管理主流程。单目标操作（踢人/转让/禁言）把目标写入 toUserId/toUsername，
     * 多目标或补充说明统一放 content（TEXT），避免超出 to_user_id 列长度。
     *
     * @param groupId    群ID
     * @param operation  操作类型，如 GROUP_MEMBER_REMOVE
     * @param operatorId 操作人ID
     * @param operatorName 操作人姓名
     * @param targetUserId 目标用户ID（无单目标时可为 null）
     * @param targetUsername 目标用户姓名（无单目标时可为 null）
     * @param detail     补充说明（可为 null）
     */
    public void logGroupOperation(String groupId, String operation, String operatorId, String operatorName,
                                  String targetUserId, String targetUsername, String detail) {
        ImMessageAuditLog auditLog = new ImMessageAuditLog();
        auditLog.setOperation(operation);
        auditLog.setSessionId(groupId);
        auditLog.setFromUserId(operatorId);
        auditLog.setFromUsername(operatorName);
        auditLog.setToUserId(targetUserId);
        auditLog.setToUsername(targetUsername);
        auditLog.setContent(detail);
        auditLog.setChatType("group");
        auditLog.setStatus("SUCCESS");

        // 在同步方法中获取请求信息
        fillRequestInfo(auditLog);

        auditLogWriter.write(auditLog);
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
