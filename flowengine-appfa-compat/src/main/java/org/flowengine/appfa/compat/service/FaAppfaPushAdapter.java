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
                // 时长三键同值：App 语音读 voiceDuration、视频读 videoDuration，原生 PC 读 duration
                int duration = message.getDuration();
                extras.put("duration", duration);
                extras.put("voiceDuration", duration);
                extras.put("videoDuration", duration);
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

    @Override
    public void pushWithdraw(String msgId, String operatorId, String peerId, String chatType) {
        if (msgId == null || msgId.isBlank() || operatorId == null || operatorId.isBlank()
            || peerId == null || peerId.isBlank()) {
            return;
        }
        try {
            String type = "group".equals(chatType) ? "group" : "friend";
            // 撤回事件复用「发消息」的推送器：受众扇出（群推全员、私聊推双方）与普通消息完全一致，
            // 差异只在报文本身——contentType 置 withdraw、正文换成占位文案，
            // 移动端（im-payload.normalizeMessage）据此清空媒体/时长/引用并渲染撤回样式。
            Map<String, Object> extras = new LinkedHashMap<>();
            extras.put("isWithdrawn", "1");
            publisher.publish(operatorId, peerId, type, "[撤回消息]", "withdraw", msgId, msgId,
                extras, System.currentTimeMillis());
        } catch (Exception e) {
            // 同 push：移动端推送失败不影响撤回主流程，轮询/历史查询按 withdraw_time 兜底
            log.warn("[FaAppfaPush] 撤回推送失败: msgId={}, err={}", msgId, e.getMessage());
        }
    }

    @Override
    public void pushReadReceipt(String readerId, String receiptTarget, String peerId,
                                String chatType, String endMsgId) {
        if (readerId == null || readerId.isBlank() || receiptTarget == null || receiptTarget.isBlank()
            || peerId == null || peerId.isBlank() || endMsgId == null || endMsgId.isBlank()) {
            return;
        }
        try {
            boolean isGroup = "group".equals(chatType);
            // 会话对端按「接收者视角」构造：群聊=groupId（App 端 groupHint 防串群），
            // 私聊=读者 userId（接收方的对端即读者本人），与 resolveRealtimePeerId 匹配口径一致
            String peerForPayload = isGroup ? peerId : readerId;
            Map<String, Object> extras = new LinkedHashMap<>();
            // endMsgId：已读覆盖到的末条消息，App 端群聊按该消息的时间点批量命中本地消息
            extras.put("endMsgId", endMsgId);
            publisher.publishState(readerId, receiptTarget, peerForPayload,
                isGroup ? "group" : "friend", endMsgId, extras, System.currentTimeMillis());
        } catch (Exception e) {
            // 回执推送失败不影响已读主流程（PC/App 双端），接收方靠历史 readState 兜底
            log.warn("[FaAppfaPush] 已读回执推送失败: readerId={}, endMsgId={}, err={}",
                readerId, endMsgId, e.getMessage());
        }
    }
}
