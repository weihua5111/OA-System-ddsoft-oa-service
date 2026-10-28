package org.flowengine.appfa.compat.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.port.ImAppfaPushPort;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261027-chenweihua：PC 原生 IM → appfa 移动端实时推送适配器。
 * <p>
 * 两端共用 im_message / im_session，PC 发送后无需回写任何表，
 * 这里只把同一条消息按 appfa 旧报文口径推到 FaSseHub（appfa 前端消费的那套字段）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FaAppfaPushAdapter implements ImAppfaPushPort {

    private final FaImRealtimePublisher publisher;

    @Override
    public void push(MessageDTO message, String chatType) {
        if (message == null || message.getMsgId() == null || message.getFromId() == null
            || message.getToUserId() == null) {
            return;
        }
        try {
            String type = "group".equals(chatType) ? "group" : "friend";
            // 扩展字段按 appfa 口径给出：文件信息 + 媒体 URL（appfa 消费 contenturl/fileUrl）
            Map<String, Object> extras = new LinkedHashMap<>();
            if (message.getFileName() != null && !message.getFileName().isBlank()) {
                extras.put("fileName", message.getFileName());
            }
            if (message.getFileSize() != null) {
                extras.put("fileSize", message.getFileSize());
            }
            if (message.getDuration() != null && message.getDuration() > 0) {
                extras.put("videoDuration", message.getDuration());
            }
            if (message.getFileUrl() != null && !message.getFileUrl().isBlank()) {
                extras.put("contenturl", message.getFileUrl());
            }
            // 20261027-chenweihua：PC 的引用回复桥接到 appfa 时转成 quotedMessage 口径
            // （键名映射 + 聊天记录摘要），否则移动端实时收到的 PC 回复消息没有引用块
            Map<String, Object> quoted = FaImService.toQuotedMessage(message.getReplyInfo());
            if (quoted != null) {
                extras.put("quotedMessage", quoted);
            }
            publisher.publish(message.getFromId(), message.getToUserId(), type,
                message.getContent(), message.getContentType(), message.getMsgId(),
                message.getMsgId(), extras, message.getTimestamp());
        } catch (Exception e) {
            // 移动端推送失败不影响 PC 主链路（移动端轮询/长轮询兜底）
            log.warn("[FaAppfaPush] 推送失败: msgId={}, err={}", message.getMsgId(), e.getMessage());
        }
    }

    /** 撤回事件推送（接口 ImAppfaPushPort 三方法契约的存量补齐，20261028）：
     *  报文复用发消息的受众扇出，contentType 置 withdraw、正文占位，移动端据此清空媒体并渲染撤回样式。 */
    @Override
    public void pushWithdraw(String msgId, String operatorId, String peerId, String chatType) {
        if (msgId == null || msgId.isBlank() || operatorId == null || operatorId.isBlank()
            || peerId == null || peerId.isBlank()) {
            return;
        }
        try {
            String type = "group".equals(chatType) ? "group" : "friend";
            Map<String, Object> extras = new LinkedHashMap<>();
            extras.put("isWithdrawn", "1");
            publisher.publish(operatorId, peerId, type, "[撤回消息]", "withdraw", msgId, msgId,
                extras, System.currentTimeMillis());
        } catch (Exception e) {
            // 同 push：移动端推送失败不影响撤回主流程，轮询/历史查询按 withdraw_time 兜底
            log.warn("[FaAppfaPush] 撤回推送失败: msgId={}, err={}", msgId, e.getMessage());
        }
    }

    /** 已读回执推送（接口 ImAppfaPushPort 三方法契约的存量补齐，20261028）：
     *  只单点推给 receiptTarget 一人（私聊=读者对端，群聊=末条消息发送者），
     *  contentType 置 msg_state，移动端就地置本地消息已读；绝不群推，防无关成员误标已读。 */
    @Override
    public void pushReadReceipt(String readerId, String receiptTarget, String peerId,
                                String chatType, String endMsgId) {
        if (readerId == null || readerId.isBlank() || receiptTarget == null || receiptTarget.isBlank()
            || peerId == null || peerId.isBlank()) {
            return;
        }
        try {
            String type = "group".equals(chatType) ? "group" : "friend";
            Map<String, Object> extras = new LinkedHashMap<>();
            extras.put("isReadReceipt", "1");
            publisher.publish(readerId, receiptTarget, type, "[已读]", "msg_state", endMsgId, endMsgId,
                extras, System.currentTimeMillis());
        } catch (Exception e) {
            // 已读回执推送失败不影响主链路，历史查询 readState 兜底
            log.warn("[FaAppfaPush] 已读回执推送失败: msgId={}, err={}", endMsgId, e.getMessage());
        }
    }
}
