package org.flowengine.application.im.service;

import java.util.List;
import java.util.Map;

/**
 * 20260902-新增：基于 Redis List 的离线消息队列。
 * <p>
 * 背景：离线消息原本只有两条路——Redis Stream（{@code STREAM_MSG_OFFLINE}）和进程内存 Map。
 * 但当前生产环境 Redis 是 3.2.10，不支持 Stream，{@code stream-enabled=false} 时
 * Stream 那条路直接被 {@code @ConditionalOnProperty} 关掉，实际只剩内存兜底：
 * 应用一重启离线消息全丢，多实例部署时 A 实例收到的消息 B 实例也补发不了。
 * <p>
 * Redis List 是 3.x 就有的基础结构（RPUSH/LPOP + EXPIRE，FIFO），用它补上「可跨实例、可持久化」这一环，
 * Stream 可用时三者并存由 replay 去重，Stream 不可用时它就是主持久化通道。
 *
 * @author ChenWeihua, FlowEngine
 */
public interface ImOfflineQueueService {

    /**
     * 入队一条离线消息。
     *
     * @param userId      接收者
     * @param envelope    消息载体，见 {@link #buildEnvelope}
     * @param ttlSeconds  队列过期时间（秒）
     */
    void enqueue(String userId, Map<String, String> envelope, long ttlSeconds);

    /**
     * 取出并清空该用户的离线消息（FIFO：循环 LPOP，单次最多 500 条）。
     *
     * @return 按入队顺序排列的消息载体列表
     */
    List<Map<String, String>> drain(String userId);

    /**
     * G1-5 新增：只读快照该用户的离线消息（LRANGE，不删除队列内容）。
     * <p>
     * 用于「先读快照 → 推送成功后才逐条确认删除」的补发流程，
     * 避免 drain 出队后推送失败导致消息永久丢失。
     *
     * @return 按入队顺序排列的消息载体（最多 500 条）
     */
    List<Map<String, String>> peek(String userId);

    /** 删除指定消息（推送成功后调用）。 */
    void remove(String userId, String msgId);

    /**
     * 批量删除指定消息（一次加锁、一次全量过滤、一次重建）。
     * <p>
     * 逐条调用 {@link #remove(String, String)} 在补发 N 条消息时会退化成 O(N²)：
     * 每次都要 LRANGE 全量 → DEL → 逐条 RPUSH 重建。批量版把整批的删除
     * 合并成一次重建，语义与逐条删除完全一致（同样只删传入集合命中的消息，
     * 同样保留未命中的原有顺序）。
     * </p>
     *
     * @param userId 接收者
     * @param msgIds 待删除的消息ID集合
     */
    void removeBatch(String userId, java.util.Collection<String> msgIds);

    /** 队列中待补发的消息条数。 */
    long size(String userId);

    /** 构造消息载体，统一字段名，避免各调用方拼错 key。 */
    static Map<String, String> buildEnvelope(String msgId, String fromId, String fromUsername, String avatar,
                                             String content, String contentType, String type, String targetId,
                                             long timestamp) {
        Map<String, String> envelope = new java.util.LinkedHashMap<>();
        envelope.put("msgId", msgId == null ? "" : msgId);
        envelope.put("fromId", fromId == null ? "" : fromId);
        envelope.put("fromUsername", fromUsername == null ? "" : fromUsername);
        envelope.put("avatar", avatar == null ? "" : avatar);
        envelope.put("content", content == null ? "" : content);
        envelope.put("contentType", contentType == null ? "TEXT" : contentType);
        envelope.put("type", type == null ? "friend" : type);
        envelope.put("targetId", targetId == null ? "" : targetId);
        envelope.put("timestamp", String.valueOf(timestamp));
        return envelope;
    }

    /** 补充媒体元数据（语音 fileUrl / duration 等），供离线补发与归一化使用 */
    static Map<String, String> withMediaMeta(Map<String, String> envelope, String fileUrl, Integer duration) {
        if (envelope == null) {
            return new java.util.LinkedHashMap<>();
        }
        if (fileUrl != null && !fileUrl.isBlank()) {
            envelope.put("fileUrl", fileUrl);
        }
        if (duration != null && duration > 0) {
            envelope.put("duration", String.valueOf(duration));
        }
        return envelope;
    }
}
