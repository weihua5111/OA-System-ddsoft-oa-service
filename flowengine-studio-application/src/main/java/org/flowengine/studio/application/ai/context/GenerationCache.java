package org.flowengine.studio.application.ai.context;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 生成结果缓存（可选能力，默认关闭）：
 * <ul>
 *   <li>key = SHA-256(页面摘要 + 指令 + promptVersionTag + tenantId + projectId)，字段按长度前缀编码避免拼接歧义；</li>
 *   <li>租户/项目隔离：key 含 tenantId/projectId，命中时再次校验条目内 tenantId/projectId/promptVersionTag 完全一致，
 *       任何租户或项目不匹配一律视为未命中（不返回越权数据）；</li>
 *   <li>TTL 可配置（默认 120 秒短 TTL），条目过期即删；容量上限可配置，超出按过期优先、最早到期优先淘汰；</li>
 *   <li>默认关闭：{@code cacheEnabled=false} 时 put 为 no-op、get 恒为空；开启需显式配置。</li>
 * </ul>
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
@Component
public class GenerationCache {

    /** 规范化缓存键（含隔离维度）。 */
    public record CacheKey(String value, String tenantId, Long projectId, String promptVersionTag) {
    }

    /** 缓存条目（保存载荷与隔离元数据用于命中复验）。 */
    public record CachedGeneration(
            String key,
            String tenantId,
            Long projectId,
            String promptVersionTag,
            String payload,
            Instant storedAt,
            Instant expiresAt
    ) {
    }

    private final boolean enabled;
    private final long ttlSeconds;
    private final int maxEntries;
    private final Clock clock;
    private final ConcurrentHashMap<String, CachedGeneration> entries = new ConcurrentHashMap<>();

    @Autowired
    public GenerationCache(ContextProperties properties) {
        this(properties != null && properties.isCacheEnabled(),
                properties == null ? 120L : properties.getCacheTtlSeconds(),
                properties == null ? 256 : properties.getCacheMaxEntries(),
                Clock.systemUTC());
    }

    public GenerationCache(boolean enabled, long ttlSeconds, int maxEntries, Clock clock) {
        this.enabled = enabled;
        this.ttlSeconds = ttlSeconds;
        this.maxEntries = Math.max(0, maxEntries);
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    public boolean enabled() {
        return enabled;
    }

    public long ttlSeconds() {
        return ttlSeconds;
    }

    public int maxEntries() {
        return maxEntries;
    }

    /** 规范化缓存键；tenantId 必须非空（空租户直接拒绝，防止越权共享）。 */
    public CacheKey key(String tenantId, Long projectId, String pageSummary, String instruction,
                        String promptVersionTag) {
        String tenant = requireTenant(tenantId);
        String summary = pageSummary == null ? "" : pageSummary;
        String instr = instruction == null ? "" : instruction;
        String tag = promptVersionTag == null ? "" : promptVersionTag;
        StringBuilder canonical = new StringBuilder();
        appendField(canonical, "v1");
        appendField(canonical, tenant);
        appendField(canonical, String.valueOf(projectId));
        appendField(canonical, tag);
        appendField(canonical, summary);
        appendField(canonical, instr);
        return new CacheKey(ContextText.sha256Hex(canonical.toString()), tenant, projectId, tag);
    }

    /** 查询缓存：关闭/未命中/已过期/隔离维度不匹配均返回空。 */
    public Optional<CachedGeneration> get(String tenantId, Long projectId, String pageSummary, String instruction,
                                          String promptVersionTag) {
        if (!enabled) {
            return Optional.empty();
        }
        CacheKey key = key(tenantId, projectId, pageSummary, instruction, promptVersionTag);
        synchronized (this) {
            CachedGeneration entry = entries.get(key.value());
            if (entry == null) {
                return Optional.empty();
            }
            Instant now = clock.instant();
            if (!now.isBefore(entry.expiresAt())) {
                entries.remove(key.value());
                return Optional.empty();
            }
            // 隔离复验（纵深防御）：租户/项目/提示词版本任一不匹配都不返回
            if (!entry.tenantId().equals(key.tenantId())
                    || !Objects.equals(entry.projectId(), key.projectId())
                    || !entry.promptVersionTag().equals(key.promptVersionTag())) {
                return Optional.empty();
            }
            return Optional.of(entry);
        }
    }

    /** 写入缓存：关闭/TTL<=0/容量 0/载荷为空时 no-op；写入前淘汰过期与超出容量的最早到期条目。 */
    public void put(String tenantId, Long projectId, String pageSummary, String instruction,
                    String promptVersionTag, String payload) {
        CacheKey key = key(tenantId, projectId, pageSummary, instruction, promptVersionTag);
        if (!enabled || payload == null || ttlSeconds <= 0 || maxEntries <= 0) {
            return;
        }
        synchronized (this) {
            Instant now = clock.instant();
            evictExpired(now);
            if (!entries.containsKey(key.value()) && entries.size() >= maxEntries) {
                evictEarliest();
            }
            Instant expiresAt = now.plusSeconds(ttlSeconds);
            entries.put(key.value(), new CachedGeneration(
                    key.value(), key.tenantId(), key.projectId(), key.promptVersionTag(), payload, now, expiresAt));
        }
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized void clear() {
        entries.clear();
    }

    private void evictExpired(Instant now) {
        Iterator<Map.Entry<String, CachedGeneration>> iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            CachedGeneration entry = iterator.next().getValue();
            if (!now.isBefore(entry.expiresAt())) {
                iterator.remove();
            }
        }
    }

    private void evictEarliest() {
        CachedGeneration earliest = null;
        for (CachedGeneration candidate : entries.values()) {
            if (earliest == null) {
                earliest = candidate;
                continue;
            }
            int cmp = candidate.expiresAt().compareTo(earliest.expiresAt());
            if (cmp < 0 || (cmp == 0 && candidate.key().compareTo(earliest.key()) < 0)) {
                earliest = candidate;
            }
        }
        if (earliest != null) {
            entries.remove(earliest.key());
        }
    }

    private static String requireTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId 不能为空（缓存必须带租户隔离维度）");
        }
        return tenantId.trim();
    }

    private static void appendField(StringBuilder out, String value) {
        out.append(value.length()).append(':').append(value).append('|');
    }
}
