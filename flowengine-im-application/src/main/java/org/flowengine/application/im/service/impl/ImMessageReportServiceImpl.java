package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImMessageReportService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.model.entity.ImMessageReport;
import org.flowengine.im.domain.repository.ImMessageReportRepository;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * IM 消息举报应用服务实现。
 * <p>被举报消息、会话、发送人一律以库里的消息行为准，不信任前端传入的 targetUserId/sessionId，
 * 避免出现「举报了 A 的消息却记到 B 头上」的伪造记录。
 * 20261206-chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMessageReportServiceImpl implements ImMessageReportService {

    /** 补充说明上限，与 im_message_report.description 列宽一致 */
    private static final int MAX_DESCRIPTION_LENGTH = 500;

    /** 允许的举报原因码（文案由前端按码渲染） */
    private static final Set<String> REASONS =
            Set.of("spam", "porn", "abuse", "illegal", "privacy", "other");

    private final ImMessageReportRepository reportRepository;
    private final ImMessageRepository messageRepository;
    private final ImSecurityUtil securityUtil;

    @Override
    public void submit(String msgId, String reason, String description) {
        String reporterId = currentUserId();
        if (msgId == null || msgId.isBlank()) {
            throw new ServiceException("请选择要举报的消息");
        }
        String reasonCode = reason == null ? "" : reason.trim();
        if (!REASONS.contains(reasonCode)) {
            throw new ServiceException("请选择举报原因");
        }
        String desc = normalizeDescription(description);

        // 消息不存在（已删除/撤回）时没有可举报对象，直接拒绝
        ImMessage message = messageRepository.findById(msgId.trim()).orElse(null);
        if (message == null) {
            throw new ServiceException("消息不存在或已被删除");
        }
        // 自己发的消息不允许举报
        if (reporterId.equals(message.getFromUserId())) {
            throw new ServiceException("不能举报自己的消息");
        }

        ImMessageReport report = new ImMessageReport();
        report.setMsgId(msgId.trim());
        report.setSessionId(message.getSessionId());
        report.setReporterId(reporterId);
        report.setTargetUserId(message.getFromUserId());
        report.setReason(reasonCode);
        report.setDescription(desc);
        report.setStatus(ImMessageReport.STATUS_PENDING);
        report.setTenantId(TenantHelper.getTenantIdOrDefault());

        // 唯一约束 (msg_id, reporter_id)：同一人重复举报同一条消息静默去重
        if (!reportRepository.save(report)) {
            throw new ServiceException("你已举报过该消息，请等待处理");
        }
        log.info("[Report] 举报成功: msgId={}, reporterId={}, targetUserId={}, reason={}",
                report.getMsgId(), reporterId, report.getTargetUserId(), reasonCode);
    }

    /**
     * 补充说明可空；超长直接截断，避免因前端未限制长度导致整条举报写库失败。
     */
    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String desc = description.trim();
        if (desc.isEmpty()) {
            return null;
        }
        return desc.length() <= MAX_DESCRIPTION_LENGTH ? desc : desc.substring(0, MAX_DESCRIPTION_LENGTH);
    }

    private String currentUserId() {
        Long userId;
        try {
            userId = securityUtil.getCurrentUserId();
        } catch (Exception e) {
            throw new ServiceException("用户未登录");
        }
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }
        return String.valueOf(userId);
    }
}
