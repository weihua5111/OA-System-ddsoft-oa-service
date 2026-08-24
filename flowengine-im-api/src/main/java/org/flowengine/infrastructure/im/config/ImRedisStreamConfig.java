package org.flowengine.infrastructure.im.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.ErrorHandler;

import java.time.Duration;
import java.util.Map;

/**
 * Redis Stream消息队列配置
 *
 * <p><b>Redis 版本要求：5.0+</b>
 * <p>Redis Stream 是 Redis 5.0 才引入的功能（XADD / XREADGROUP / XACK / XGROUP 等命令），
 * 5.0 以下版本开启 {@code flowengine.im.stream-enabled=true} 会持续抛
 * "ERR unknown command 'XREADGROUP'" 异常。
 *
 * @author 陈伟华
 * @note 20260401-新增，基于Redis Stream的消息队列配置
 * @note 20260807-补充 Redis 5.0+ 版本要求注释
 */
@Configuration
@EnableScheduling
// 【2026-08-07】当前 Redis 服务端版本 3.2.10 必须保持 stream-enabled=false；升级到 Redis 5.0+ 后再打开
@ConditionalOnProperty(prefix = "flowengine.im", name = "stream-enabled", havingValue = "true", matchIfMissing = false)
public class ImRedisStreamConfig {
    private static final Logger log = LoggerFactory.getLogger(ImRedisStreamConfig.class);

    // ==================== Stream Key 常量 ====================

    /** 消息发送Stream */
    public static final String STREAM_MSG_SEND = "im:stream:msg:send";

    /** 消息推送Stream */
    public static final String STREAM_MSG_PUSH = "im:stream:msg:push";

    /** 离线消息Stream */
    public static final String STREAM_MSG_OFFLINE = "im:stream:msg:offline";

    /** 死信队列Stream */
    public static final String STREAM_MSG_DLQ = "im:stream:msg:dlq";

    // ==================== 消费者组常量 ====================

    /** 消息发送消费者组 */
    public static final String GROUP_MSG_SEND = "im:group:msg:send";

    /** 消息推送消费者组 */
    public static final String GROUP_MSG_PUSH = "im:group:msg:push";

    /** 离线消息消费者组 */
    public static final String GROUP_MSG_OFFLINE = "im:group:msg:offline";

    // ==================== Bean配置 ====================

    /**
     * Redis Stream消息监听容器配置
     */
    @Bean
    public StreamMessageListenerContainer.StreamMessageListenerContainerOptions<String, MapRecord<String, String, String>> streamMessageListenerContainerOptions() {
        return StreamMessageListenerContainer.StreamMessageListenerContainerOptions
                .builder()
                // 批量大小
                .batchSize(100)
                // 轮询超时时间
                .pollTimeout(Duration.ofSeconds(3))
                // 序列化器
                .serializer(new StringRedisSerializer())
                // 错误处理器
                .errorHandler(new StreamMessageErrorHandler())
                .build();
    }

    /**
     * StreamMessageListenerContainer Bean
     */
    @Bean
    public StreamMessageListenerContainer<String, MapRecord<String, String, String>> streamMessageListenerContainer(
            StreamMessageListenerContainer.StreamMessageListenerContainerOptions<String, MapRecord<String, String, String>> options,
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory redisConnectionFactory) {
        return StreamMessageListenerContainer.create(redisConnectionFactory, options);
    }

    /**
     * RedisStreamTemplate
     */
    @Bean("imStreamTemplate")
    public RedisTemplate<String, String> imStreamTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(new StringRedisSerializer());
        template.afterPropertiesSet();
        return template;
    }

    /**
     * Stream初始化器
     */
    @Bean
    public StreamInitializer streamInitializer(RedisTemplate<String, String> imStreamTemplate) {
        return new StreamInitializer(imStreamTemplate);
    }

    /**
     * Stream初始化类
     */
    public static class StreamInitializer {
        private final RedisTemplate<String, String> redisTemplate;
        private static final Logger log = LoggerFactory.getLogger(StreamInitializer.class);

        public StreamInitializer(RedisTemplate<String, String> redisTemplate) {
            this.redisTemplate = redisTemplate;
            initStreams();
        }

        private void initStreams() {
            createStreamIfNotExists(STREAM_MSG_SEND, GROUP_MSG_SEND);
            createStreamIfNotExists(STREAM_MSG_PUSH, GROUP_MSG_PUSH);
            createStreamIfNotExists(STREAM_MSG_OFFLINE, GROUP_MSG_OFFLINE);
            createStreamIfNotExists(STREAM_MSG_DLQ, "im:group:dlq");
            log.info("[IM-Stream] Redis Stream初始化完成");
        }

        private void createStreamIfNotExists(String streamKey, String groupName) {
            try {
                StreamOperations<String, String, String> ops = redisTemplate.opsForStream();
                
                // 检查Stream是否存在
                Boolean exists = redisTemplate.hasKey(streamKey);
                if (Boolean.FALSE.equals(exists)) {
                    // 创建Stream
                    ops.add(MapRecord.create(streamKey, Map.of("init", "initialize")));
                }

                // 创建消费者组
                try {
                    ops.createGroup(streamKey, ReadOffset.from("0"), groupName);
                    log.info("[IM-Stream] 创建Stream消费者组成功: stream={}, group={}", streamKey, groupName);
                } catch (Exception e) {
                    // 消费者组已存在忽略
                    log.info("[IM-Stream] 消费者组已存在: stream={}, group={}", streamKey, groupName);
                }
            } catch (Exception e) {
                log.warn("[IM-Stream] Stream初始化失败: stream={}, group={}, error={}",
                    streamKey, groupName, e.getMessage());
            }
        }
    }

    /**
     * Stream消息错误处理器
     */
    private static class StreamMessageErrorHandler implements ErrorHandler {
        private static final Logger log = LoggerFactory.getLogger(StreamMessageErrorHandler.class);

        @Override
        public void handleError(Throwable t) {
            log.error("[IM-Stream] Stream消息处理错误: error={}", t.getMessage(), t);
        }
    }
}
