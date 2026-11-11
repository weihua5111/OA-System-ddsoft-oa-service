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

    // ==================== 步骤「布局配置」本机缓存 ====================

    /**
     * 布局配置缓存条目上限。超出后整体清空（配置类数据重建成本低，不必做精细淘汰）。
     */
    private static final int LAYOUT_CACHE_MAX = 512;

    /**
     * 布局配置兜底 TTL：正常失效由写路径 AFTER_COMMIT 精确触发，这里只防"绕开接口直接改库"的极端情况。
     */
    private static final long LAYOUT_TTL_MILLIS = 120_000L;

    /**
     * 20261111-chenweihua：步骤布局配置聚合结果缓存（本机内存）。
     *
     * <p><b>缓存的是什么</b>：详情页打开/切换步骤时，{@code ProcessInstanceConfigService}
     * 会把该步骤的 form_config、button_config、6 个展示开关聚合成一份布局配置。
     * 这份内容只由 {@code (modelId, procVersion, stepId)} 决定，与具体实例无关，
     * 是典型的「配置类数据」，每次详情页请求都重新查库 + 解析 JSON 完全没必要。</p>
     *
     * <p><b>为什么不放 Redis</b>：单条只有几 KB，本机内存取用零网络开销；
     * 多节点各自缓存互不影响，写路径只清本机，其他节点由集群变更消息 + TTL 兜底，
     * 比每次请求多一次 Redis 往返更划算。</p>
     *
     * <p><b>一致性</b>：
     * <ul>
     *   <li>本机保存：{@code StepSettingCommandApplicationService} 在 AFTER_COMMIT 里调用
     *       {@link #clearLayouts()}，配置一改，下一次详情页请求立即回源拿新配置；</li>
     *   <li>他机保存：{@code StepSettingChangeStreamController} 收到集群变更消息后调用
     *       {@link #clearLayouts()}，不依赖 TTL 等待；</li>
     *   <li>TTL 仅作为「消息丢失 / 绕开接口直接改库」的兜底。</li>
     * </ul></p>
     *
     * <p><b>只读约定</b>：缓存里的 Map 会被多个请求共享，调用方只能读，
     * 不得就地修改（聚合逻辑在 put 之前已经全部做完）。</p>
     */
    private final java.util.concurrent.ConcurrentHashMap<String, LayoutEntry> layoutCache =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 布局缓存条目：聚合结果 + 过期时间戳（毫秒）。 */
    private record LayoutEntry(java.util.Map<String, Object> layout, long expireAt) {
    }

    /**
     * 读取布局配置缓存。
     *
     * @param modelId     流程模型 ID
     * @param procVersion 版本号
     * @param stepId      步骤 ID；整版本聚合时传 {@code "*"}
     * @return 命中且未过期返回布局配置（只读）；否则返回 null 由调用方回源
     */
    public java.util.Map<String, Object> getLayout(String modelId, Integer procVersion, String stepId) {
        String k = layoutKey(modelId, procVersion, stepId);
        if (k == null) {
            return null;
        }
        LayoutEntry entry = layoutCache.get(k);
        if (entry == null) {
            return null;
        }
        if (entry.expireAt() < System.currentTimeMillis()) {
            layoutCache.remove(k);
            return null;
        }
        return entry.layout();
    }

    /**
     * 写入布局配置缓存（失败/参数不全直接忽略，永不影响主流程）。
     */
    public void putLayout(String modelId, Integer procVersion, String stepId, java.util.Map<String, Object> layout) {
        String k = layoutKey(modelId, procVersion, stepId);
        if (k == null || layout == null || layout.isEmpty()) {
            return;
        }
        // 容量保护：配置数据重建很便宜，超限直接清空，不做 LRU 维护
        if (layoutCache.size() >= LAYOUT_CACHE_MAX) {
            layoutCache.clear();
        }
        // 存入前浅拷贝外层键值：调用方后续若继续往自己的 Map 里补键（例如往 profile 里填实例字段），
        // 不会污染缓存；内层 formConfig / funList 由调用方保证「聚合完成后不再修改」。
        layoutCache.put(k, new LayoutEntry(new java.util.LinkedHashMap<>(layout),
                System.currentTimeMillis() + LAYOUT_TTL_MILLIS));
    }

    /**
     * 失效全部布局配置缓存 —— 由写路径 AFTER_COMMIT 与集群变更消息触发。
     *
     * <p><b>为什么整体清空而不是按 (modelId, 版本, 步骤) 精确删</b>：
     * 缓存 key 里的 modelId 取自 {@code fe_wf_inst_info.modelid}（数字 ID），
     * 而写路径与集群消息里带的可能是 {@code model_xxx}（modelKey），同一份配置在两种形态下
     * 会形成不同 key；再加上「历史版本按 (modelKey, version) 落到另一条模型行」的情况，
     * 精确删只要漏掉一种形态，旧布局就会继续命中缓存。
     * 布局条目总量上限只有 {@link #LAYOUT_CACHE_MAX}，重建成本是一次带索引的配置查询，
     * 写配置本身又是低频操作，整体清空既简单又保证「配置一改立即生效」。
     */
    public void clearLayouts() {
        layoutCache.clear();
    }

    /** 布局缓存 key；参数不全时返回 null（不做任何缓存）。 */
    private static String layoutKey(String modelId, Integer procVersion, String stepId) {
        if (modelId == null || modelId.isBlank() || procVersion == null || stepId == null || stepId.isBlank()) {
            return null;
        }
        return modelId + "|" + procVersion + "|" + stepId;
    }
}
