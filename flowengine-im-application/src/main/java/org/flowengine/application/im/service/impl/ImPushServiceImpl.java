package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImMessageEndpointService;
import org.flowengine.application.im.service.ImOfflineMessageService;
import org.flowengine.application.im.service.ImPushService;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.flowengine.infrastructure.im.service.ImStreamProducerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * IM消息推送服务实现
 * <p>
 * 提供高性能异步推送能力：
 * - Redis Stream 异步推送
 * - SSE 实时推送（直接推送）
 * - 推送失败自动补偿离线消息
 *
 * @author FlowEngine
 * @date 2026-08-07
 */
@Slf4j
@Service
public class ImPushServiceImpl implements ImPushService {

    /**
     * 【2026-08-07 适配】Redis < 5.0 不支持 Stream 时 producer 不存在（@ConditionalOnProperty），
     * 用 @Nullable 注入。Stream 推送方法会先判断非空再调用 producer，否则直接走 SSE/降级路径。
     */
    @Nullable
    private final ImStreamProducerService streamProducerService;
    private final ImMessageEndpointService messageEndpointService;
    private final ImSseService sseService;
    /**
     * 【2026-08-08 新增】离线消息服务（内存兜底）。
     * <p>
     * 当 Redis Stream 不可用（{@code streamProducerService == null}）时，
     * 离线补偿路径改走 {@link ImOfflineMessageService#store} 把消息写入内存离线队列，
     * 用户上线时由 {@link ImMessageEndpointServiceImpl#replayOffline} 统一补发，
     * 与 {@link ImMessageEndpointServiceImpl} / {@link ImOfflineMessageServiceImpl} 行为对齐。
     */
    private final ImOfflineMessageService offlineMessageService;

    private static final int MAX_RETRY_COUNT = 3;
    /** 离线消息 TTL：7 天（秒） */
    private static final long OFFLINE_TTL_SECONDS = 7L * 24 * 60 * 60;

    /** 【2026-08-07 适配】Redis < 5.0 时 producer 可能为 null */
    @Autowired
    public ImPushServiceImpl(
            @Nullable ImStreamProducerService streamProducerService,
            ImMessageEndpointService messageEndpointService,
            ImSseService sseService,
            ImOfflineMessageService offlineMessageService) {
        this.streamProducerService = streamProducerService;
        this.messageEndpointService = messageEndpointService;
        this.sseService = sseService;
        this.offlineMessageService = offlineMessageService;
    }

    @Override
    @Async("imPushExecutor")
    public void pushToStreamAsync(String toUserId, String msgId, String content) {
        // 【2026-08-07 适配】Redis < 5.0 时 producer 不存在，跳过 Stream 推送
        if (streamProducerService == null) {
            log.debug("[Push] Redis Stream 推送跳过（stream-enabled=false 或 producer 未注入）: toUserId={}, msgId={}",
                    toUserId, msgId);
            return;
        }
        long startTime = System.currentTimeMillis();
        int retryCount = 0;

        while (retryCount < MAX_RETRY_COUNT) {
            try {
                streamProducerService.pushMessage(toUserId, msgId, content);
                long cost = System.currentTimeMillis() - startTime;
                log.info("[Push] Redis Stream推送成功: toUserId={}, msgId={}, cost={}ms",
                        toUserId, msgId, cost);
                return;
            } catch (Exception e) {
                retryCount++;
                log.warn("[Push] Redis Stream推送失败 (第{}次): toUserId={}, msgId={}, err={}",
                        retryCount, toUserId, msgId, e.getMessage());
                if (retryCount < MAX_RETRY_COUNT) {
                    try {
                        Thread.sleep(100L * retryCount);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }

        log.error("[Push] Redis Stream推送重试耗尽: toUserId={}, msgId={}, retries={}",
                toUserId, msgId, retryCount);
    }

    @Override
    @Async("imPushExecutor")
    public void pushToWebSocketAsync(MessageDTO message) {
        long startTime = System.currentTimeMillis();
        int retryCount = 0;

        while (retryCount < MAX_RETRY_COUNT) {
            try {
                // 直接通过 SSE 推送
                pushViaSse(message);
                long cost = System.currentTimeMillis() - startTime;
                log.info("[Push] SSE推送成功: msgId={}, cost={}ms",
                        message.getMsgId(), cost);
                return;
            } catch (Exception e) {
                retryCount++;
                log.warn("[Push] SSE推送失败 (第{}次): msgId={}, err={}",
                        retryCount, message.getMsgId(), e.getMessage());
                if (retryCount < MAX_RETRY_COUNT) {
                    try {
                        Thread.sleep(100L * retryCount);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }

        log.error("[Push] SSE推送重试耗尽，触发离线补偿: msgId={}", message.getMsgId());
        fallbackToOffline(message);
    }

    @Override
    public void pushWithFallback(MessageDTO message, String toUserId) {
        long startTime = System.currentTimeMillis();
        boolean streamSuccess = false;
        boolean sseSuccess = false;

        // 1. 尝试推送到 Redis Stream（保证消息持久化）
        // 【2026-08-07 适配】Redis < 5.0 时 producer 不存在，跳过 Stream 推送
        if (streamProducerService != null) {
            try {
                streamProducerService.pushMessage(toUserId, message.getMsgId(), message.getContent());
                streamSuccess = true;
                log.debug("[Push] Stream推送成功: toUserId={}, msgId={}", toUserId, message.getMsgId());
            } catch (Exception e) {
                log.warn("[Push] Stream推送失败: toUserId={}, msgId={}, err={}",
                        toUserId, message.getMsgId(), e.getMessage());
            }
        } else {
            log.debug("[Push] Stream 推送跳过（producer 未注入）: toUserId={}, msgId={}", toUserId, message.getMsgId());
        }

        // 2. 直接通过 SSE 推送（实时推送）
        try {
            pushViaSse(message);
            sseSuccess = true;
            log.debug("[Push] SSE推送成功: toUserId={}, msgId={}", toUserId, message.getMsgId());
        } catch (Exception e) {
            log.warn("[Push] SSE推送失败: toUserId={}, msgId={}, err={}",
                    toUserId, message.getMsgId(), e.getMessage());
        }

        long cost = System.currentTimeMillis() - startTime;

        // 3. 判断推送结果
        if (streamSuccess && sseSuccess) {
            // 完全成功
            log.info("[Push] 推送完成(完全成功): toUserId={}, msgId={}, cost={}ms",
                    toUserId, message.getMsgId(), cost);
        } else if (streamSuccess && !sseSuccess) {
            // Stream成功，SSE失败（用户可能离线），需要离线补偿
            log.warn("[Push] SSE推送失败，存入离线队列: toUserId={}, msgId={}",
                    toUserId, message.getMsgId());
            // 注意：消息已在Stream中，Consumer会处理
        } else if (!streamSuccess && !sseSuccess) {
            // 两者都失败，触发离线补偿
            log.error("[Push] 推送均失败，触发离线补偿: toUserId={}, msgId={}, cost={}ms",
                    toUserId, message.getMsgId(), cost);
            fallbackToOffline(message);
        }
    }

    /**
     * 通过SSE推送消息
     */
    private void pushViaSse(MessageDTO message) {
        String toUserId = message.getToUserId();

        // 检查用户是否在线
        if (!sseService.isUserOnline(toUserId)) {
            log.debug("[Push] 用户离线，跳过SSE推送: toUserId={}", toUserId);
            throw new RuntimeException("用户离线");
        }

        // 获取发送者信息
        Long fromId = message.getFromUserId() != null ? Long.parseLong(message.getFromUserId()) : 0L;
        String fromUsername = message.getFromUsername() != null ? message.getFromUsername() : "未知用户";
        // MessageDTO 有 fromUserPhoto 字段，不是 fromAvatar
        String fromAvatar = message.getFromUserPhoto() != null ? message.getFromUserPhoto() : "";
        String content = message.getContent() != null ? message.getContent() : "";
        String contentType = message.getContentType() != null ? message.getContentType() : "1";
        String cid = message.getCid() != null ? message.getCid() : message.getMsgId();
        // 使用 sendTime 或 timestamp
        Long timestamp;
        if (message.getSendTime() != null) {
            timestamp = message.getSendTime().toInstant(java.time.ZoneOffset.ofHours(8)).toEpochMilli();
        } else if (message.getTimestamp() != null) {
            timestamp = message.getTimestamp();
        } else {
            timestamp = System.currentTimeMillis();
        }

        // 判断消息类型
        String type = message.getType();
        if ("group".equalsIgnoreCase(type) || "GROUP".equalsIgnoreCase(type)) {
            // 群聊消息：toUserId 就是 groupId
            sseService.pushGroupMessage(toUserId, fromId, fromUsername, fromAvatar,
                    content, contentType, cid, timestamp);
        } else {
            // 单聊消息
            sseService.pushFriendMessage(fromId, fromUsername, fromAvatar,
                    toUserId, content, contentType, cid, timestamp);
        }
    }

    /**
     * 离线补偿
     * <p>
     * 【2026-08-08 修复】之前直接调用 {@code streamProducerService.sendOfflineMessage(...)}，
     * 当 Redis < 5.0 关闭 Stream（{@code streamProducerService == null}）时会抛 NPE。
     * <p>
     * 现改为：
     * <ul>
     *   <li>Redis Stream 可用：写入 Stream 离线队列（原有路径）</li>
     *   <li>Redis Stream 不可用：写入 {@link ImOfflineMessageService} 内存离线队列，<br>
     *       用户上线后由 {@link ImMessageEndpointServiceImpl#replayOffline} 统一补发</li>
     * </ul>
     * 这样在当前生产环境（Redis 3.2.10，stream-enabled=false）下不会再 NPE，离线消息也能完整保留。
     */
    private void fallbackToOffline(MessageDTO message) {
        String toUserId = message.getToUserId();
        String msgId = message.getMsgId();

        // 分支 1：Redis Stream 可用，写入 Stream 离线队列
        if (streamProducerService != null) {
            try {
                streamProducerService.sendOfflineMessage(
                        toUserId,
                        msgId,
                        message.getContent(),
                        OFFLINE_TTL_SECONDS * 1000L // 7天 TTL（毫秒）
                );
                log.info("[Push] 离线消息已存入 Redis Stream: toUserId={}, msgId={}",
                        toUserId, msgId);
                return;
            } catch (Exception e) {
                log.error("[Push] 离线消息存入 Redis Stream 失败，回退到内存离线队列: toUserId={}, msgId={}, err={}",
                        toUserId, msgId, e.getMessage(), e);
                // 落入分支 2 继续兜底
            }
        } else {
            log.warn("[Push] Redis Stream 未启用（stream-enabled=false 或 producer 未注入），" +
                            "离线消息改走内存队列: toUserId={}, msgId={}",
                    toUserId, msgId);
        }

        // 分支 2：Redis Stream 不可用或写入失败，写入内存离线队列
        // 内存队列在用户上线时由 ImMessageEndpointServiceImpl.replayOffline() 统一补发
        try {
            if (offlineMessageService != null) {
                offlineMessageService.store(toUserId, message, OFFLINE_TTL_SECONDS);
                log.info("[Push] 离线消息已存入内存队列: toUserId={}, msgId={}", toUserId, msgId);
            } else {
                // 理论不会发生（ImOfflineMessageService 是常驻 Service），最后兜底打印错误
                log.error("[Push] 离线补偿失败（offlineMessageService 未注入）: toUserId={}, msgId={}",
                        toUserId, msgId);
            }
        } catch (Exception e) {
            log.error("[Push] 离线消息存入内存队列失败: toUserId={}, msgId={}, err={}",
                    toUserId, msgId, e.getMessage(), e);
        }
    }
}
