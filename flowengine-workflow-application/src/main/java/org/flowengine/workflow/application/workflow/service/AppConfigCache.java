package org.flowengine.workflow.application.workflow.service;

import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 流程定义级「应用配置」（fe_wf_model.kb_set）的进程内缓存。
 *
 * <p>业务表格页首访、翻页、搜索时，后端每个请求都要读一次 kb_set 做「是否启用」门禁，
 * 而配置本身极少变化，重复读库与反序列化属于纯浪费。缓存命中后这部分开销归零，
 * 同时流程设置页、应用配置弹窗的读取也一并受益。
 *
 * <p>一致性由写穿保证：唯一写入口 saveModelKbSet 在事务提交后立即 put 新值，
 * 配置一改缓存即刻生效，不存在等 TTL 过期的空窗；删除模型时显式失效，
 * 避免已删除流程仍从缓存读出旧配置。TTL 只用于兜底「外部直接改库」这类
 * 应用感知不到的变更，以及集群中非写实例最终收敛。
 *
 * <p>缓存值统一是 kb_set 原文而不是解析后的 Map：getkbSet 每次返回新的 Map 实例，
 * 调用方若修改返回值不会污染缓存，也避免了嵌套配置的深拷贝开销。
 *
 * <p>多实例部署提示：本缓存是进程内的，若同一流程的配置可能在另一个实例被修改，
 * 需要补一条变更广播（Redis pub/sub）或把版本号放 Redis 做校验，
 * 否则非写实例会等到 TTL 到期才看到新配置。
 */
@Component
public class AppConfigCache {

    /** 兜底过期时间；应用内改动走写穿，不依赖它 */
    private static final long TTL_NANOS = TimeUnit.MINUTES.toNanos(10);

    /** 流程定义量级上限，超出后整体重建，避免长期运行无限增长 */
    private static final int MAX_SIZE = 2000;

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    /**
     * 读取配置原文。
     *
     * @return 空串表示库里确实没有配置，未命中或已过期返回 empty
     */
    public Optional<String> get(String modelId) {
        String key = normalize(modelId);
        if (key.isEmpty()) {
            return Optional.empty();
        }
        Entry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (System.nanoTime() - entry.createdAt() >= TTL_NANOS) {
            entries.remove(key, entry);
            return Optional.empty();
        }
        return Optional.of(entry.json());
    }

    /** 写入/覆盖配置原文；写穿时调用方传入的就是本次落库的 JSON */
    public void put(String modelId, String json) {
        String key = normalize(modelId);
        if (key.isEmpty()) {
            return;
        }
        if (entries.size() >= MAX_SIZE) {
            evictExpired();
        }
        entries.put(key, new Entry(json == null ? "" : json, System.nanoTime()));
    }

    public void invalidate(String modelId) {
        String key = normalize(modelId);
        if (!key.isEmpty()) {
            entries.remove(key);
        }
    }

    private void evictExpired() {
        long now = System.nanoTime();
        entries.entrySet().removeIf(e -> now - e.getValue().createdAt() >= TTL_NANOS);
        // 仍超上限时整体丢弃，下次访问回源重建；配置体量小，重建代价可忽略
        if (entries.size() >= MAX_SIZE) {
            entries.clear();
        }
    }

    private String normalize(String modelId) {
        return modelId == null ? "" : modelId.trim();
    }

    private record Entry(String json, long createdAt) {
    }
}
