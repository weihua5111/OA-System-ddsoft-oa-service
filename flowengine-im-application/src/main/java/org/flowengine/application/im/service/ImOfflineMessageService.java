package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.OfflineMessageDTO;

import java.util.List;
import java.util.Map;

/**
 * IM离线消息服务
 */
public interface ImOfflineMessageService {

    void store(String userId, MessageDTO message, long ttlSeconds);

    List<OfflineMessageDTO> listPending(String userId);

    void remove(String userId, String msgId);

    /**
     * 20260902-新增：按 msgId 取离线消息的完整载体（含发送者昵称/头像/消息类型）。
     * <p>
     * 背景：{@link OfflineMessageDTO} 只带 content，补发时发送者信息无从还原，
     * 前端收到的离线消息一律显示成「系统消息」。补发方拿到载体后应优先用它重建消息。
     *
     * @return 载体 Map，未缓存时返回 null（调用方需自行降级为只带 content 的推送）
     */
    Map<String, String> getEnvelope(String msgId);

    /**
     * 20260902-新增：取出该用户在 Redis List 离线队列中待补发的消息载体。
     * <p>
     * 与 {@link #listPending} 的内存队列并列，两者可能重复，调用方需按 msgId 去重。
     */
    List<Map<String, String>> drainQueue(String userId);

    /**
     * G1-5 新增：只读快照 Redis List 离线队列（不删除）。
     * <p>
     * 补发流程改为「先读快照 → 推送成功后才逐条确认删除」，
     * 避免 drain 出队后推送失败导致消息永久丢失。
     */
    List<Map<String, String>> peekQueue(String userId);
}
