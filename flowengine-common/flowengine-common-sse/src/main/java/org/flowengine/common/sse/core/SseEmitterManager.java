package org.flowengine.common.sse.core;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.sse.dto.SseMessageDto;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 管理 Server-Sent Events (SSE) 连接
 *
 */
@Slf4j
public class SseEmitterManager {

    /**
     * 订阅的频道
     */
    private final static String SSE_TOPIC = "global:sse";

    private final static Map<Long, Map<String, SseEmitter>> USER_TOKEN_EMITTERS = new ConcurrentHashMap<>();

    public SseEmitterManager() {
        // 2026-05-02 陈伟华 定时执行 SSE 心跳检测，自动清理失效连接
        SpringUtils.getBean(ScheduledExecutorService.class)
            .scheduleWithFixedDelay(this::sseMonitor, 60L, 60L, TimeUnit.SECONDS);
    }

    /**
     * 建立与指定用户的 SSE 连接
     *
     * @param userId 用户的唯一标识符，用于区分不同用户的连接
     * @param token  用户的唯一令牌，用于识别具体的连接
     * @return 返回一个 SseEmitter 实例，客户端可以通过该实例接收 SSE 事件
     */
    // 日志Token截断，修复SEC-H7明文Token泄露
    public SseEmitter connect(Long userId, String token) {
        if (userId == null || token == null) {
            // 注意这里的取值必须先做空判断：token 为 null 时直接取 length 会让参数校验分支自己抛 NPE
            log.warn("SSE连接失败: userId或token为空, userId={}, token={}***", userId, maskToken(token));
            return null;
        }
        // 从 USER_TOKEN_EMITTERS 中获取或创建当前用户的 SseEmitter 映射表（ConcurrentHashMap）
        // 每个用户可以有多个 SSE 连接，通过 token 进行区分
        Map<String, SseEmitter> emitters = USER_TOKEN_EMITTERS.computeIfAbsent(userId, k -> new ConcurrentHashMap<>());

        // 先完成旧连接（异步清理），再创建新连接
        // 注意：不在此处同步移除，避免旧连接的异步回调在新连接创建后触发导致新连接被误删
        SseEmitter oldEmitter = emitters.get(token);
        if (oldEmitter != null) {
            // 异步关闭旧连接，其 onCompletion 回调会从 map 中移除
            try {
                oldEmitter.complete();
            } catch (Exception ignored) {
                // 忽略重复关闭异常
            }
        }

        // 创建一个新的 SseEmitter 实例，超时时间设置为一天 避免连接之后直接关闭浏览器导致连接停滞
        SseEmitter emitter = new SseEmitter(86400000L);

        // 先 put 再注册回调，避免竞态条件
        emitters.put(token, emitter);

        // 当 emitter 完成、超时或发生错误时，从映射表中移除对应的 token
        emitter.onCompletion(() -> {
            // 使用 get + containsKey 检查，避免重复移除
            SseEmitter current = emitters.get(token);
            if (current == emitter) {
                emitters.remove(token, emitter);
            }
        });
        emitter.onTimeout(() -> {
            SseEmitter current = emitters.get(token);
            if (current == emitter) {
                emitters.remove(token, emitter);
            }
        });
        emitter.onError((e) -> {
            SseEmitter current = emitters.get(token);
            if (current == emitter) {
                emitters.remove(token, emitter);
            }
        });

        try {
            // 向客户端发送一条连接成功的事件
            emitter.send(SseEmitter.event().comment("connected"));
        } catch (Exception e) {
            // catch Exception 而不是 IOException
            // SseEmitter.send 在 emitter 已被 complete / 超时 / 错误的情况下会抛
            // IllegalStateException("ResponseBodyEmitter has already completed")，
            // 仅 catch IOException 会逃逸到 GlobalExceptionHandler，污染错误日志。
            // 这里统一视为"客户端提前断开"，清理后返回 null 让调用方走默认处理。
            // 安全加固：SSE 令牌可换取用户的实时消息流，日志只保留前 10 位用于定位
            log.debug("SSE 连接后首次 send 失败（客户端可能已断开）: userId={}, token={}***, err={}",
                    userId, maskToken(token), e.getMessage());
            try {
                emitters.remove(token);
                emitter.complete();
            } catch (Exception ignored) {
                // 忽略重复关闭异常
            }
            return null;
        }
        return emitter;
    }

    /**
     * 断开指定用户的 SSE 连接
     *
     * @param userId 用户的唯一标识符，用于区分不同用户的连接
     * @param token  用户的唯一令牌，用于识别具体的连接
     */
    public void disconnect(Long userId, String token) {
        if (userId == null || token == null) {
            return;
        }
        Map<String, SseEmitter> emitters = USER_TOKEN_EMITTERS.get(userId);
        if (MapUtil.isNotEmpty(emitters)) {
            try {
                SseEmitter sseEmitter = emitters.get(token);
                sseEmitter.send(SseEmitter.event().comment("disconnected"));
                sseEmitter.complete();
            } catch (Exception ignore) {
            }
            emitters.remove(token);
        } else {
            USER_TOKEN_EMITTERS.remove(userId);
        }
    }

    /**
     * SSE 心跳检测，关闭无效连接
     */
    /**
     * 本机公共 SSE 连接总数（按连接计，不按用户计）。
     *
     * <p>20261219-chenweihua：容量预警要连接数口径——同一用户开多个标签页就是多条连接，
     * 只数 {@code USER_TOKEN_EMITTERS} 的用户数会低估。</p>
     */
    public static int connectionCount() {
        int total = 0;
        for (Map<String, SseEmitter> emitters : USER_TOKEN_EMITTERS.values()) {
            total += emitters.size();
        }
        return total;
    }

    public void sseMonitor() {
        final SseEmitter.SseEventBuilder heartbeat = SseEmitter.event().comment("heartbeat");
        // 记录需要移除的用户ID
        List<Long> toRemoveUsers = new ArrayList<>();

        USER_TOKEN_EMITTERS.forEach((userId, emitterMap) -> {
            if (CollUtil.isEmpty(emitterMap)) {
                toRemoveUsers.add(userId);
                return;
            }

            emitterMap.entrySet().removeIf(entry -> {
                try {
                    entry.getValue().send(heartbeat);
                    return false;
                } catch (Exception ex) {
                    try {
                        entry.getValue().complete();
                    } catch (Exception ignore) {
                        // 忽略重复关闭异常
                    }
                    return true; // 发送失败 → 移除该连接
                }
            });

            // 移除空连接用户
            if (emitterMap.isEmpty()) {
                toRemoveUsers.add(userId);
            }
        });

        // 循环结束后统一清理空用户，避免并发修改异常
        toRemoveUsers.forEach(USER_TOKEN_EMITTERS::remove);
    }

    /**
     * 订阅SSE消息主题，并提供一个消费者函数来处理接收到的消息
     *
     * @param consumer 处理SSE消息的消费者函数
     */
    public void subscribeMessage(Consumer<SseMessageDto> consumer) {
        RedisUtils.subscribe(SSE_TOPIC, SseMessageDto.class, consumer);
    }

    /**
     * 向指定的用户会话发送消息
     *
     * @param userId  要发送消息的用户id
     * @param message 要发送的消息内容
     */
    public void sendMessage(Long userId, String message) {
        Map<String, SseEmitter> emitters = USER_TOKEN_EMITTERS.get(userId);
        if (MapUtil.isNotEmpty(emitters)) {
            // 先遍历再移除，避免 ConcurrentModificationException
            List<String> keysToRemove = new ArrayList<>();
            for (Map.Entry<String, SseEmitter> entry : emitters.entrySet()) {
                try {
                    entry.getValue().send(SseEmitter.event()
                        .name("message")
                        .data(message));
                } catch (Exception e) {
                    // 标记需要移除的 key，避免在遍历时修改
                    keysToRemove.add(entry.getKey());
                }
            }
            // 统一移除失效的连接
            for (String key : keysToRemove) {
                SseEmitter remove = emitters.remove(key);
                if (remove != null) {
                    try {
                        remove.complete();
                    } catch (Exception ignored) {
                        // 忽略重复关闭异常
                    }
                }
            }
        } else {
            USER_TOKEN_EMITTERS.remove(userId);
        }
    }

    /**
     * 本机全用户会话发送消息
     *
     * @param message 要发送的消息内容
     */
    public void sendMessage(String message) {
        for (Long userId : USER_TOKEN_EMITTERS.keySet()) {
            sendMessage(userId, message);
        }
    }

    /**
     * 发布SSE订阅消息
     *
     * @param sseMessageDto 要发布的SSE消息对象
     */
    public void publishMessage(SseMessageDto sseMessageDto) {
        SseMessageDto broadcastMessage = new SseMessageDto();
        broadcastMessage.setMessage(sseMessageDto.getMessage());
        broadcastMessage.setUserIds(sseMessageDto.getUserIds());
        RedisUtils.publish(SSE_TOPIC, broadcastMessage, consumer -> {
            log.info("SSE发送主题订阅消息topic:{} session keys:{} message:{}",
                SSE_TOPIC, sseMessageDto.getUserIds(), sseMessageDto.getMessage());
        });
    }

    /**
     * 向所有的用户发布订阅的消息(群发)
     *
     * @param message 要发布的消息内容
     */
    public void publishAll(String message) {
        SseMessageDto broadcastMessage = new SseMessageDto();
        broadcastMessage.setMessage(message);
        RedisUtils.publish(SSE_TOPIC, broadcastMessage, consumer -> {
            log.info("SSE发送主题订阅消息topic:{} message:{}", SSE_TOPIC, message);
        });
    }

    /**
     * 日志用的令牌脱敏：只保留前 10 位，够定位问题又不会让拿到日志的人直接接管连接。
     * 入参允许为 null，避免参数校验分支在打日志这一步自己抛异常。
     */
    private static String maskToken(String token) {
        if (token == null) {
            return null;
        }
        return cn.hutool.core.util.StrUtil.sub(token, 0, Math.min(10, token.length()));
    }
}
