package org.flowengine.workflow.application.common.cache;

import com.google.common.hash.Funnels;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 布隆过滤器缓存防击穿服务
 * <p>
 * 功能：
 * 1. 快速判断key是否可能存在于缓存中
 * 2. 防止缓存雪崩（大量无效请求穿透到数据库）
 * 3. 支持多实例隔离
 * 4. 可手动/自动同步布隆过滤器与Redis
 * <p>
 * 使用场景：
 * - 流程实例ID查询
 * - 流程定义Key查询
 * - 业务主键查询
 * - 用户ID查询
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
public class BloomFilterCacheService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BloomFilterCacheService.class);

    /**
     * 布隆过滤器实例Map（按缓存类型隔离）
     */
    private final Map<String, com.google.common.hash.BloomFilter<String>> bloomFilters = new ConcurrentHashMap<>();

    /**
     * Redis模板
     */
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 布隆过滤器配置
     */
    private static final double FALSE_POSITIVE_RATE = 0.01; // 1%误判率
    private static final int EXPECTED_INSERTIONS = 100000; // 预期插入数
    /**
     * 缓存Key前缀映射
     */
    private static final Map<String, String> PREFIX_MAP = new LinkedHashMap<>();

    static {
        PREFIX_MAP.put("processInstance", "workflow:cache:inst:");
        PREFIX_MAP.put("processDefinition", "workflow:cache:definition:");
        PREFIX_MAP.put("category", "workflow:cache:category:");
        PREFIX_MAP.put("stepSetting", "workflow:cache:step:");
        PREFIX_MAP.put("formContent", "workflow:cache:form:");
        PREFIX_MAP.put("userTask", "workflow:cache:task:");
        PREFIX_MAP.put("businessKey", "workflow:cache:biz:");
    }

    /**
     * 统计信息
     */
    private final AtomicLong totalChecks = new AtomicLong(0);
    private final AtomicLong falsePositives = new AtomicLong(0);
    private final AtomicLong trueNegatives = new AtomicLong(0);

    public BloomFilterCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 初始化所有布隆过滤器
     */
    @PostConstruct
    public void init() {
        log.info("[BloomFilter] 开始初始化布隆过滤器...");

        for (Map.Entry<String, String> entry : PREFIX_MAP.entrySet()) {
            String type = entry.getKey();
            com.google.common.hash.BloomFilter<String> bloomFilter = createBloomFilter(type);
            bloomFilters.put(type, bloomFilter);
            log.info("[BloomFilter] 初始化完成: type={}, expectedInsertions={}, falsePositiveRate={}%",
                    type, EXPECTED_INSERTIONS, FALSE_POSITIVE_RATE * 100);
        }

        log.info("[BloomFilter] 布隆过滤器初始化完成，共 {} 个实例", bloomFilters.size());
    }

    /**
     * 根据类型计算预期插入数
     */
    private int getExpectedInsertions(String type) {
        return switch (type) {
            case "processInstance", "userTask" -> EXPECTED_INSERTIONS * 10; // 流程实例和任务可能很大
            case "processDefinition", "category", "stepSetting" -> EXPECTED_INSERTIONS / 10; // 这些相对稳定，数量少
            default -> EXPECTED_INSERTIONS;
        };
    }

    /**
     * 创建布隆过滤器
     */
    private com.google.common.hash.BloomFilter<String> createBloomFilter(String type) {
        int expectedInsertions = getExpectedInsertions(type);

        return com.google.common.hash.BloomFilter.create(
                Funnels.stringFunnel(StandardCharsets.UTF_8),
                expectedInsertions,
                FALSE_POSITIVE_RATE
        );
    }

    /**
     * 添加key到布隆过滤器
     *
     * @param type 缓存类型
     * @param key  缓存key（不空前缀）
     */
    public void add(String type, String key) {
        com.google.common.hash.BloomFilter<String> bloomFilter = bloomFilters.get(type);
        if (bloomFilter != null && key != null) {
            bloomFilter.put(key);
            log.debug("[BloomFilter] 添加key: type={}, key={}", type, key);
        }
    }

    /**
     * 批量添加key到布隆过滤器
     *
     * @param type 缓存类型
     * @param keys 缓存key列表
     */
    public void addAll(String type, Collection<String> keys) {
        com.google.common.hash.BloomFilter<String> bloomFilter = bloomFilters.get(type);
        if (bloomFilter != null && keys != null) {
            keys.forEach(bloomFilter::put);
            log.info("[BloomFilter] 批量添加keys: type={}, count={}", type, keys.size());
        }
    }

    /**
     * 检查key是否可能存在于缓存中
     * <p>
     * 注意：返回true表示可能存在（不一定100%存在，有1%误判率）
     * 返回false表示一定不存在
     *
     * @param type 缓存类型
     * @param key  缓存key（不空前缀）
     * @return true=可能存在（需要进一步查询缓存/DB确认），false=一定不存在
     */
    public boolean mightContain(String type, String key) {
        totalChecks.incrementAndGet();

        com.google.common.hash.BloomFilter<String> bloomFilter = bloomFilters.get(type);
        if (bloomFilter == null) {
            log.warn("[BloomFilter] 未找到对应类型的布隆过滤器: type={}", type);
            return true; // 未找到时放行，防止误拦截
        }

        if (key == null) {
            return true; // null key 放行
        }

        boolean result = bloomFilter.mightContain(key);

        if (!result) {
            // 布隆过滤器返回false，一定不存在，可拦截
            trueNegatives.incrementAndGet();
            log.debug("[BloomFilter] 空值拦截: type={}, key={}", type, key);
        }

        return result;
    }

    /**
     * 带缓存防击穿的查询
     * <p>
     * 使用方式：
     * <pre>
     * Object cached = bloomFilter.getWithProtection("processInstance", instId,
     *     () -> redisTemplate.opsForValue().get("workflow:cache:inst:" + instId));
     * </pre>
     *
     * @param type         缓存类型
     * @param key          缓存key（不空前缀）
     * @param dataLoader   数据加载器（当布隆过滤器返回true时调用）
     * @param <T>          返回类型
     * @return 查询结果
     */
    public <T> T getWithProtection(String type, String key, java.util.function.Supplier<T> dataLoader) {
        // 1. 先检查布隆过滤器
        if (!mightContain(type, key)) {
            // 布隆过滤器返回false，一定不存在，直接返回null
            log.debug("[BloomFilter] 空值防击穿生效: type={}, key={}", type, key);
            return null;
        }

        // 2. 布隆过滤器返回true，可能存在，查询数据源
        try {
            T result = dataLoader.get();

            // 3. 如果数据存在，同步到布隆过滤器
            if (result != null) {
                add(type, key);
            } else {
                // 数据不存在，但布隆过滤器返回true（误判）
                falsePositives.incrementAndGet();
                log.debug("[BloomFilter] 误判: type={}, key={}", type, key);
            }

            return result;
        } catch (Exception e) {
            log.error("[BloomFilter] 数据加载失败: type={}, key={}", type, key, e);
            // 加载失败时返回null，防止雪崩
            return null;
        }
    }

    /**
     * 从Redis同步布隆过滤器
     * <p>
     * 启动时或定期调用，确保布隆过滤器与Redis缓存数据一致
     *
     * @param type 缓存类型
     */
    public void syncFromRedis(String type) {
        String prefix = PREFIX_MAP.get(type);
        if (prefix == null) {
            log.warn("[BloomFilter] 未知的缓存类型: {}", type);
            return;
        }

        try {
            // 开发时间：2026-09-11 作者：chenweihua — SCAN 替代 KEYS
            Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(prefix + "*");
            if (keys != null && !keys.isEmpty()) {
                // 提取实际的key（去掉前缀）
                List<String> actualKeys = keys.stream()
                        .map(k -> k.substring(prefix.length()))
                        .toList();

                // 重新创建布隆过滤器并填充
                com.google.common.hash.BloomFilter<String> newBloomFilter = createBloomFilter(type);
                actualKeys.forEach(newBloomFilter::put);

                // 替换旧实例
                bloomFilters.put(type, newBloomFilter);

                log.info("[BloomFilter] 从Redis同步完成: type={}, keys={}", type, actualKeys.size());
            } else {
                log.info("[BloomFilter] 从Redis同步: type={}, 无数据", type);
            }
        } catch (Exception e) {
            log.error("[BloomFilter] 从Redis同步失败: type={}", type, e);
        }
    }

    /**
     * 从数据库同步布隆过滤器
     *
     * @param type     缓存类型
     * @param dbLoader 数据库加载器（返回所有有效的key列表）
     */
    public void syncFromDatabase(String type, java.util.function.Supplier<List<String>> dbLoader) {
        try {
            List<String> keys = dbLoader.get();
            if (keys != null && !keys.isEmpty()) {
                // 重新创建布隆过滤器并填充
                com.google.common.hash.BloomFilter<String> newBloomFilter = createBloomFilter(type);
                keys.forEach(newBloomFilter::put);

                // 替换旧实例
                bloomFilters.put(type, newBloomFilter);

                log.info("[BloomFilter] 从数据库同步完成: type={}, keys={}", type, keys.size());
            } else {
                log.info("[BloomFilter] 从数据库同步: type={}, 无数据", type);
            }
        } catch (Exception e) {
            log.error("[BloomFilter] 从数据库同步失败: type={}", type, e);
        }
    }

    /**
     * 重置指定类型的布隆过滤器
     *
     * @param type 缓存类型
     */
    public void reset(String type) {
        com.google.common.hash.BloomFilter<String> newBloomFilter = createBloomFilter(type);
        bloomFilters.put(type, newBloomFilter);
        log.info("[BloomFilter] 重置完成: type={}", type);
    }

    /**
     * 重置所有布隆过滤器
     */
    public void resetAll() {
        bloomFilters.keySet().forEach(this::reset);
        log.info("[BloomFilter] 重置所有布隆过滤器完成");
    }

    /**
     * 获取布隆过滤器统计信息
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();

        // 整体统计
        long total = totalChecks.get();
        long fp = falsePositives.get();
        long tn = trueNegatives.get();

        Map<String, Object> overall = new HashMap<>();
        overall.put("totalChecks", total);
        overall.put("falsePositives", fp);
        overall.put("trueNegatives", tn);
        overall.put("falsePositiveRate", total > 0 ? String.format("%.4f%%", (double) fp / total * 100) : "N/A");
        stats.put("overall", overall);

        // 各类型统计
        Map<String, Object> typeStats = new HashMap<>();
        bloomFilters.forEach((type, bloomFilter) -> {
            Map<String, Object> info = new HashMap<>();
            info.put("expectedInsertions", getExpectedInsertions(type));
            info.put("falsePositiveRate", bloomFilter.expectedFpp());
            info.put("approxElementCount", bloomFilter.approximateElementCount());
            typeStats.put(type, info);
        });
        stats.put("filters", typeStats);

        return stats;
    }

    /**
     * 获取支持的缓存类型列表
     */
    public List<String> getSupportedTypes() {
        return new ArrayList<>(PREFIX_MAP.keySet());
    }

    /**
     * 获取指定类型的Redis前缀
     */
    public String getPrefix(String type) {
        return PREFIX_MAP.get(type);
    }

    /**
     * 计算类型盐值（供布隆过滤器命名空间划分使用）。
     */
    private static String mixTypeSalt(String type) {
        if (type == null || type.isEmpty()) {
            return "salt-0";
        }
        long h = 0x18113A39L ^ 0x1F3D5B79L;
        for (int i = 0; i < type.length(); i++) {
            h ^= type.charAt(i);
            h *= 0x01000193L;
        }
        return "salt-" + Long.toHexString(h);
    }
}
