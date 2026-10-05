package org.flowengine.workflow.application.workflow.service.stepsetting;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.vo.StepSettingVO;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 步骤配置读缓存 —— 审计报告 §9.3 C1。
 *
 * <p>职责：把"单 step 全量配置（{@link StepSettingVO}）"以 (modelId, procVersion, stepId) 为粒度缓存到 Redis，
 * 供读路径（{@code GET /workflow/step/setting/get}）在 Tab 懒加载时避免重复回表。
 *
 * <h3>为什么不用 HighPerformanceCacheService 的 setCache / getCache</h3>
 * <p>那两个方法走 {@code RedisTemplate<String,Object>} + {@code RedisSerializer.json()}
 * （即 {@code GenericJackson2JsonRedisSerializer}：内部 ObjectMapper 未注册 JavaTimeModule，且开启了
 * default typing）。而 {@link StepSettingVO} 同时含 {@code JsonNode} 与 {@code LocalDateTime}：
 * 前者会被 default typing 写成带 {@code @class} 的结构、后者在缺少 JavaTimeModule 时直接序列化失败。
 * 更关键的是本项目此前<strong>没有任何调用方</strong>用过这两个方法，等于从未被真实验证过。
 * <p>因此这里改用 {@code StringRedisTemplate} + 应用自身的 {@code ObjectMapper}
 * （Spring Boot 装配，已含 JavaTimeModule）自行完成 JSON 编解码：编解码两端是同一个 Mapper，
 * 往返结果确定，不依赖 Redis 侧的 Jackson 配置。
 *
 * <h3>与运维缓存接口的兼容</h3>
 * <p>key 前缀沿用 {@code HighPerformanceCacheService} 的 step 前缀（{@code workflow:cache:step:}），
 * 因此 {@code WorkflowCacheController} 的 {@code /cache/status}（SCAN 计数）、
 * {@code /cache/clear?type=step}（按 key 删除）、{@code /cache/warmup}（GET 触摸）对本缓存同样生效。
 *
 * <h3>可用性（硬约定）</h3>
 * <p>全部方法<strong>永不抛异常</strong>：Redis 不可用、反序列化失败一律按"未命中"处理并降级回源，
 * 绝不影响读路径与写路径的可用性。
 *
 * <h3>一致性</h3>
 * <p>TTL 仅 {@link #TTL}（60 秒），只作为"失效消息丢失"的兜底。正常路径：
 * <ul>
 *   <li>本机写入 → {@code StepSettingCommandApplicationService} 在事务 AFTER_COMMIT 精确失效本机缓存</li>
 *   <li>他机写入 → {@code StepSettingChangeStreamController} 收到集群变更消息后按版本整体失效本机缓存</li>
 * </ul>
 *
 * @author chenweihua
 * @since 2026-10-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepSettingCacheService {

    /** key 前缀：与 HighPerformanceCacheService.STEP_SETTING_PREFIX 一致，便于运维侧统一统计与清理 */
    public static final String KEY_PREFIX = "workflow:cache:step:";

    /** 兜底 TTL。刻意取短值：失效消息丢失时脏缓存最多存活 60 秒 */
    private static final Duration TTL = Duration.ofSeconds(60);

    /** SCAN 单批大小 */
    private static final long SCAN_CHUNK = 500L;

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * 读缓存。
     *
     * <p>每次调用都返回"新反序列化出来的对象"，因此调用方（如 Tab 投影）可以安全地就地修改返回值，
     * 不会污染缓存中的内容。
     *
     * @return 命中返回 VO；未命中 / Redis 异常 / 反序列化失败 一律返回 null（由调用方回源）
     */
    public StepSettingVO get(String modelId, Integer procVersion, String stepId) {
        if (modelId == null || procVersion == null || stepId == null) {
            return null;
        }
        try {
            String json = stringRedisTemplate.opsForValue().get(key(modelId, procVersion, stepId));
            if (json == null || json.isBlank()) {
                return null;
            }
            return objectMapper.readValue(json, StepSettingVO.class);
        } catch (Exception e) {
            // 降级为未命中：宁可多查一次库，也不能让缓存故障阻断读路径
            log.warn("[StepSettingCache] 读取失败，降级回源: modelId={}, procVersion={}, stepId={}, err={}",
                    modelId, procVersion, stepId, e.getMessage());
            return null;
        }
    }

    /**
     * 写缓存（始终写"全量 VO"，与 Tab 无关；Tab 投影在回源后由查询服务完成）。
     * <p>失败仅记日志，不影响主流程。
     */
    public void put(String modelId, Integer procVersion, String stepId, StepSettingVO vo) {
        if (modelId == null || procVersion == null || stepId == null || vo == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(vo);
            stringRedisTemplate.opsForValue().set(key(modelId, procVersion, stepId), json, TTL);
        } catch (Exception e) {
            log.warn("[StepSettingCache] 写入失败（忽略）: modelId={}, procVersion={}, stepId={}, err={}",
                    modelId, procVersion, stepId, e.getMessage());
        }
    }

    /**
     * 精确失效单个 step 的缓存 —— 供写路径在事务 AFTER_COMMIT 调用。
     */
    public void evict(String modelId, Integer procVersion, String stepId) {
        if (modelId == null || procVersion == null || stepId == null) {
            return;
        }
        try {
            stringRedisTemplate.delete(key(modelId, procVersion, stepId));
        } catch (Exception e) {
            log.warn("[StepSettingCache] 失效失败（TTL 兜底）: modelId={}, procVersion={}, stepId={}, err={}",
                    modelId, procVersion, stepId, e.getMessage());
        }
    }

    /**
     * 按版本整体失效 —— 供集群收到他机变更消息时调用。
     * <p>用 SCAN（而非 KEYS）遍历 {@code workflow:cache:step:{modelId}:{procVersion}:*}，避免阻塞 Redis。
     *
     * @return 实际删除的 key 数；异常时返回 0
     */
    public int evictVersion(String modelId, Integer procVersion) {
        if (modelId == null || procVersion == null) {
            return 0;
        }
        String pattern = KEY_PREFIX + modelId + ":" + procVersion + ":*";
        try {
            List<String> keys = new ArrayList<>();
            try (Cursor<String> cursor = stringRedisTemplate.scan(
                    ScanOptions.scanOptions().match(pattern).count(SCAN_CHUNK).build())) {
                while (cursor.hasNext()) {
                    keys.add(cursor.next());
                }
            }
            if (keys.isEmpty()) {
                return 0;
            }
            Long deleted = stringRedisTemplate.delete(keys);
            return deleted == null ? 0 : deleted.intValue();
        } catch (Exception e) {
            log.warn("[StepSettingCache] 按版本失效失败（TTL 兜底）: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, e.getMessage());
            return 0;
        }
    }

    /** 缓存 key：{@code workflow:cache:step:{modelId}:{procVersion}:{stepId}} */
    private static String key(String modelId, Integer procVersion, String stepId) {
        return KEY_PREFIX + modelId + ":" + procVersion + ":" + stepId;
    }
}
