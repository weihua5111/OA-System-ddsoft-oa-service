package org.flowengine.infrastructure.im.util;

import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 20260911-新增：用 SCAN 替代 KEYS，避免阻塞 Redis。
 */
public final class ImRedisKeyScanner {

    private ImRedisKeyScanner() {
    }

    /**
     * @param pattern Redis glob，如 {@code im:user:online:*}
     * @param maxKeys 最多返回条数（防止预热/清理打满内存）
     */
    public static Set<String> scan(RedisTemplate<?, ?> redisTemplate, String pattern, int maxKeys) {
        if (redisTemplate == null || pattern == null || pattern.isBlank() || maxKeys <= 0) {
            return Set.of();
        }
        Set<String> keys = redisTemplate.execute((RedisCallback<Set<String>>) connection -> {
            Set<String> found = new LinkedHashSet<>();
            ScanOptions options = ScanOptions.scanOptions().match(pattern).count(200).build();
            try (Cursor<byte[]> cursor = connection.scan(options)) {
                while (cursor.hasNext() && found.size() < maxKeys) {
                    found.add(new String(cursor.next(), StandardCharsets.UTF_8));
                }
            }
            return found;
        });
        return keys != null ? keys : Set.of();
    }
}
