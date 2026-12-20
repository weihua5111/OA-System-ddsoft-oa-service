package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.output.StatusOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Redis 管理服务
 * <p>
 * 使用 StringRedisTemplate 执行原生命令（INFO/TYPE/TTL/DUMP等）<br>
 * 使用 RedisUtils（Redisson）执行数据读写操作<br>
 * 读取操作统一用 try-catch 包裹，防止 Kryo 反序列化失败导致整页报错
 *
 */
@Slf4j
@Service
public class SysRedisService {

    /**
     * 全类共用一条 Lettuce 连接。
     *
     * <p>原实现每个命令都 {@code redisClient.connect()} 再 close：一次「键列表」请求
     * （50 个键 × TYPE/TTL/长度/预览）要新建 200+ 条连接，每条都要 TCP 握手 + AUTH + SELECT，
     * 在 Windows 上叠加延迟确认，实测 /monitor/redis/keys 单次 40s。
     *
     * <p>Lettuce 的 {@link StatefulRedisConnection} 本身是线程安全且命令多路复用的，
     * 全类共享一条即可；连接断开时按 isOpen() 重建。
     */
    private volatile StatefulRedisConnection<String, String> sharedConnection;

    /** 键列表接口最多收集多少个匹配键：监控页只需要一页，超出的键没有展示价值，纯占内存 */
    private static final int SEARCH_KEY_CAP = 5000;

    /** 批量删除单次最多处理多少个键：防止 pattern 写宽时，一次请求长时间占着共享连接不放 */
    private static final int DELETE_KEY_CAP = 10000;

    private final RedisClient redisClient;

    public SysRedisService(@Qualifier("lettuceRedisClient") RedisClient redisClient) {
        this.redisClient = redisClient;
    }

    /** 取共享连接（懒建；已断开则重建）。调用方不要关闭它。 */
    private StatefulRedisConnection<String, String> connection() {
        StatefulRedisConnection<String, String> conn = sharedConnection;
        if (conn == null || !conn.isOpen()) {
            synchronized (this) {
                conn = sharedConnection;
                if (conn == null || !conn.isOpen()) {
                    conn = redisClient.connect();
                    sharedConnection = conn;
                }
            }
        }
        return conn;
    }

    /** 容器关闭时释放共享连接，避免线程/句柄泄漏 */
    @jakarta.annotation.PreDestroy
    public void destroy() {
        StatefulRedisConnection<String, String> conn = sharedConnection;
        sharedConnection = null;
        if (conn != null) {
            try {
                conn.close();
            } catch (Exception ignored) {
            }
        }
    }

    // ─────────────────────────────────────────
    // 服务器信息
    // ─────────────────────────────────────────

    public Map<String, Object> getServerInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        try {
            String infoStr = executeCommand("INFO");
            Map<String, String> infoMap = parseInfoString(infoStr);
            // Redis 6+ 的 INFO 默认段不含 commandstats，需要单独执行 INFO commandstats 合并进来
            if (infoMap.keySet().stream().noneMatch(k -> k.startsWith("cmdstat_"))) {
                try {
                    String cmdStatsStr = executeCommand("INFO commandstats");
                    if (cmdStatsStr != null && !cmdStatsStr.startsWith("(error)")) {
                        infoMap.putAll(parseInfoString(cmdStatsStr));
                    }
                } catch (Exception ignored) {
                }
            }

            long usedMemory = parseLong(infoMap.get("used_memory"), 0);
            long maxmemory = parseLong(infoMap.get("maxmemory"), 0);
            long totalSystemMemory = parseLong(infoMap.get("total_system_memory"), 0);
            long connectedClients = parseLong(infoMap.get("connected_clients"), 0);
            long usedMemoryPeak = parseLong(infoMap.get("used_memory_peak"), 0);
            long maxclients = parseLong(infoMap.get("maxclients"), 10000);
            long uptimeSeconds = parseLong(infoMap.get("uptime_in_seconds"), 0);
            long keyCount = estimateKeyCount();

            // 内存使用率：优先 maxmemory 上限；未设限时用宿主机总内存（INFO memory 的 total_system_memory）做基准，
            // 不再用写死的 8GB（会把几 MB 的占用显示成严重失真的百分比）
            String memUsage = "N/A";
            long effectiveMaxmemory = maxmemory > 0 ? maxmemory : totalSystemMemory;
            if (effectiveMaxmemory > 0 && usedMemory > 0) {
                double pct = (double) usedMemory / effectiveMaxmemory * 100;
                memUsage = String.format("%.2f%%", Math.min(pct, 100.0));
            }

            // 运行时间（天时分秒）
            String uptimeInDays = formatUptime(uptimeSeconds);

            info.put("redisVersion", infoMap.getOrDefault("redis_version", "N/A"));
            info.put("redisMode", infoMap.getOrDefault("redis_mode", "standalone"));
            info.put("tcpPort", parseLong(infoMap.get("tcp_port"), 6379L));
            info.put("connectedClients", connectedClients);
            info.put("uptimeInSeconds", uptimeSeconds);
            info.put("uptimeInDays", uptimeInDays);
            info.put("usedMemory", String.valueOf(usedMemory));
            info.put("usedMemoryHuman", infoMap.getOrDefault("used_memory_human", formatBytes(usedMemory)));
            info.put("usedMemoryPeak", String.valueOf(usedMemoryPeak));
            String peakHuman = infoMap.get("used_memory_peak_human");
            info.put("usedMemoryPeakHuman", (peakHuman != null && !peakHuman.equalsIgnoreCase("N/A")) ? peakHuman : formatBytes(usedMemoryPeak));
            info.put("totalMemoryHuman", maxmemory > 0 ? formatBytes(maxmemory) : "N/A");
            info.put("memFragmentationRatio", infoMap.getOrDefault("mem_fragmentation_ratio", "N/A"));
            info.put("maxclients", maxclients);
            info.put("memUsage", memUsage);
            info.put("cpuUsage", infoMap.getOrDefault("used_cpu_sys", "N/A"));
            info.put("keyCount", keyCount);
            info.put("lastSyncTime", System.currentTimeMillis());
            info.put("status", "connected");
            info.put("commandStats", parseCommandStats(infoMap));
            info.put("rdbSave", infoMap.getOrDefault("rdb_last_bgsave_status", "N/A"));
            info.put("aofEnabled", infoMap.getOrDefault("aof_enabled", "no"));
            info.put("archBits", infoMap.getOrDefault("arch_bits", "N/A"));
            info.put("osInfo", infoMap.getOrDefault("os", "N/A"));
            info.put("gccVersion", infoMap.getOrDefault("gcc_version", "N/A"));
            // 原始 INFO 字段（snake_case），供 /monitor/cache 缓存监控页直接使用
            info.put("rawInfo", infoMap);
        } catch (Exception e) {
            log.error("获取 Redis 服务器信息失败", e);
            info.put("status", "error");
            info.put("error", e.getMessage());
        }
        return info;
    }

    /**
     * 估算键数量（DBSIZE）
     *
     * <p>：删掉原来的 KEYS * 兜底——DBSIZE 是 O(1)，
     * 取不到时说明连接本身不可用，再用 KEYS * 只会把 Redis 拖得更死。
     */
    private long estimateKeyCount() {
        try {
            String dbsize = executeCommand("DBSIZE");
            if (dbsize != null && !dbsize.trim().isEmpty()) {
                return Long.parseLong(dbsize.trim());
            }
        } catch (Exception ignored) {
        }
        return 0L;
    }

    // ─────────────────────────────────────────
    // 键搜索
    // ─────────────────────────────────────────

    public Map<String, Object> searchKeys(String pattern, int page, int size) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            String effectivePattern = (pattern == null || pattern.isEmpty()) ? "*" : pattern;

            // KEYS * 改为 SCAN。
            // KEYS 是 O(N) 阻塞命令，键空间大时会把 Redis 单线程卡住（实测本接口 40s），
            // 期间所有业务读写排队；SCAN 分批返回，不阻塞，代价是 total 在超过上限时为近似值。
            List<String> matchedKeys = withConnection((conn, cmd) -> {
                List<String> keys = scanKeys(cmd, effectivePattern, SEARCH_KEY_CAP);
                List<String> sorted = new ArrayList<>(keys);
                Collections.sort(sorted);
                return sorted;
            });

            long total = matchedKeys.size();
            int fromIndex = (page - 1) * size;
            int toIndex = Math.min(fromIndex + size, matchedKeys.size());

            List<Map<String, Object>> keyList = new ArrayList<>();
            if (fromIndex < matchedKeys.size()) {
                for (String key : matchedKeys.subList(fromIndex, toIndex)) {
                    keyList.add(getKeyInfo(key));
                }
            }

            result.put("total", total);
            result.put("list", keyList);
            result.put("page", page);
            result.put("size", size);
        } catch (Exception e) {
            log.error("搜索键失败: pattern={}", pattern, e);
            result.put("total", 0);
            result.put("list", Collections.emptyList());
            result.put("error", e.getMessage());
        }
        return result;
    }

    // ─────────────────────────────────────────
    // 键信息
    // ─────────────────────────────────────────

    public Map<String, Object> getKeyInfo(String key) {
        Map<String, Object> info = new LinkedHashMap<>();
        try {
            info.put("key", key);

            // 获取类型
            String type = getKeyType(key);
            info.put("type", type);
            info.put("encoding", getEncoding(type));

            // 获取 TTL
            long ttl = getKeyTtl(key);
            info.put("ttl", ttl);
            info.put("ttlText", formatTtl(ttl));

            // 根据类型获取大小和元素数量（全部使用 Redis 原生命令，避免 Redisson 反序列化失败）
            switch (type) {
                case "string": {
                    try {
                        String strlen = executeCommand("STRLEN " + key);
                        if (strlen != null && !strlen.trim().isEmpty() && !strlen.startsWith("(error)")) {
                            long size = Long.parseLong(strlen.trim());
                            info.put("size", size);
                            info.put("sizeText", formatBytes(size));
                        } else {
                            info.put("size", 0L);
                            info.put("sizeText", "0 B");
                        }
                    } catch (Exception e) {
                        info.put("size", 0L);
                        info.put("sizeText", "[反序列化失败]");
                    }
                    info.put("elements", 1L);
                    info.put("preview", generateStringPreview(key));
                    break;
                }
                case "list": {
                    try {
                        String llen = executeCommand("LLEN " + key);
                        long sz = parseLong(llen, 0);
                        info.put("size", sz);
                        info.put("sizeText", sz + " 项");
                        info.put("elements", sz);
                        info.put("preview", generateListPreview(key, sz));
                    } catch (Exception e) {
                        info.put("size", 0L);
                        info.put("sizeText", "[反序列化失败]");
                        info.put("elements", 0L);
                    }
                    break;
                }
                case "set": {
                    try {
                        String scard = executeCommand("SCARD " + key);
                        long sz = parseLong(scard, 0);
                        info.put("size", sz);
                        info.put("sizeText", sz + " 项");
                        info.put("elements", sz);
                        info.put("preview", generateSetPreview(key));
                    } catch (Exception e) {
                        info.put("size", 0L);
                        info.put("sizeText", "[反序列化失败]");
                        info.put("elements", 0L);
                    }
                    break;
                }
                case "hash": {
                    try {
                        String hlen = executeCommand("HLEN " + key);
                        long sz = parseLong(hlen, 0);
                        info.put("size", sz);
                        info.put("sizeText", sz + " 字段");
                        info.put("elements", sz);
                        info.put("preview", generateHashPreview(key));
                    } catch (Exception e) {
                        info.put("size", 0L);
                        info.put("sizeText", "[反序列化失败]");
                        info.put("elements", 0L);
                    }
                    break;
                }
                case "zset": {
                    try {
                        String zcard = executeCommand("ZCARD " + key);
                        long sz = parseLong(zcard, 0);
                        info.put("size", sz);
                        info.put("sizeText", sz + " 项");
                        info.put("elements", sz);
                        info.put("preview", generateZSetPreview(key));
                    } catch (Exception e) {
                        info.put("size", 0L);
                        info.put("sizeText", "[反序列化失败]");
                        info.put("elements", 0L);
                    }
                    break;
                }
                default: {
                    // 未知类型，用 DUMP 获取序列化后的字节长度
                    try {
                        String dump = executeCommand("DUMP " + key);
                        if (dump != null && !dump.isEmpty() && !dump.startsWith("(error)")) {
                            byte[] decoded = java.util.Base64.getDecoder().decode(dump);
                            info.put("size", (long) decoded.length);
                            info.put("sizeText", formatBytes(decoded.length));
                        } else {
                            info.put("size", 0L);
                            info.put("sizeText", "-");
                        }
                    } catch (Exception e) {
                        info.put("size", 0L);
                        info.put("sizeText", "-");
                    }
                    info.put("elements", 0L);
                    break;
                }
            }
        } catch (Exception e) {
            log.warn("获取键信息失败: key={}, {}", key, e.getMessage());
            info.put("error", e.getMessage());
        }
        return info;
    }

    public String getKeyType(String key) {
        try {
            String type = executeCommand("TYPE " + key);
            if (type != null && !type.trim().isEmpty()) {
                return type.trim();
            }
        } catch (Exception ignored) {}
        return "unknown";
    }

    private long getKeyTtl(String key) {
        try {
            String ttlStr = executeCommand("TTL " + key);
            if (ttlStr != null && !ttlStr.trim().isEmpty()) {
                return Long.parseLong(ttlStr.trim());
            }
        } catch (Exception ignored) {}
        return -2;
    }

    // ─────────────────────────────────────────
    // 键值读写（全部 try-catch，防止 Kryo 反序列化失败）
    // ─────────────────────────────────────────

    public Map<String, Object> getValue(String key) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            String type = getKeyType(key);
            result.put("type", type);

            switch (type) {
                case "string": {
                    try {
                        String s = executeCommand("GET " + key);
                        if (s != null && !s.startsWith("(error)") && !s.isEmpty()) {
                            result.put("value", s);
                            result.put("size", s.getBytes(StandardCharsets.UTF_8).length);
                        } else {
                            result.put("value", null);
                            result.put("size", 0L);
                        }
                    } catch (Exception e) {
                        result.put("value", null);
                        result.put("size", 0L);
                    }
                    break;
                }
                case "list": {
                    try {
                        String lr = executeCommand("LRANGE " + key + " 0 -1");
                        List<String> strList = new ArrayList<>();
                        if (lr != null && !lr.startsWith("(error)")) {
                            for (String line : lr.split("\n")) {
                                strList.add(line);
                            }
                        }
                        result.put("value", strList);
                        result.put("size", strList.size());
                    } catch (Exception e) {
                        result.put("value", Collections.emptyList());
                        result.put("size", 0L);
                    }
                    break;
                }
                case "set": {
                    try {
                        String smembers = executeCommand("SMEMBERS " + key);
                        List<String> strSet = new ArrayList<>();
                        if (smembers != null && !smembers.startsWith("(error)")) {
                            for (String line : smembers.split("\n")) {
                                strSet.add(line);
                            }
                        }
                        result.put("value", strSet);
                        result.put("size", strSet.size());
                    } catch (Exception e) {
                        result.put("value", Collections.emptyList());
                        result.put("size", 0L);
                    }
                    break;
                }
                case "hash": {
                    try {
                        String hgetall = executeCommand("HGETALL " + key);
                        Map<String, String> strMap = new LinkedHashMap<>();
                        if (hgetall != null && !hgetall.startsWith("(error)") && !hgetall.isEmpty()) {
                            for (String line : hgetall.split("\n")) {
                                int idx = line.indexOf(':');
                                if (idx > 0) {
                                    strMap.put(line.substring(0, idx), line.substring(idx + 1));
                                }
                            }
                        }
                        result.put("value", strMap);
                        result.put("size", strMap.size());
                    } catch (Exception e) {
                        result.put("value", Collections.emptyMap());
                        result.put("size", 0L);
                    }
                    break;
                }
                case "zset": {
                    try {
                        String zrange = executeCommand("ZRANGE " + key + " 0 -1 WITHSCORES");
                        List<String> strZset = new ArrayList<>();
                        if (zrange != null && !zrange.startsWith("(error)")) {
                            for (String line : zrange.split("\n")) {
                                strZset.add(line);
                            }
                        }
                        result.put("value", strZset);
                        result.put("size", strZset.size());
                    } catch (Exception e) {
                        result.put("value", Collections.emptyList());
                        result.put("size", 0L);
                    }
                    break;
                }
                default: {
                    result.put("value", null);
                    result.put("size", 0L);
                    break;
                }
            }
            result.put("success", true);
        } catch (Exception e) {
            log.warn("获取键值失败: key={}, {}", key, e.getMessage());
            result.put("success", false);
            result.put("error", e.getMessage());
        }
        return result;
    }

    // ─────────────────────────────────────────
    // 增删改操作
    // ─────────────────────────────────────────

    public boolean setValue(String key, String value, Long expire) {
        try {
            return withConnection((conn, cmd) -> {
                cmd.set(key, value);
                if (expire != null && expire > 0) cmd.expire(key, expire);
                return true;
            });
        } catch (Exception e) {
            log.error("设置值失败: key={}", key, e);
            return false;
        }
    }

    public boolean setHashValue(String key, String field, String value) {
        try {
            return withConnection((conn, cmd) -> {
                cmd.hset(key, field, value);
                return true;
            });
        } catch (Exception e) {
            log.error("设置 Hash 字段失败: key={}, field={}", key, field, e);
            return false;
        }
    }

    public boolean deleteKey(String key) {
        try {
            return withConnection((conn, cmd) -> cmd.del(key) > 0);
        } catch (Exception e) {
            log.error("删除键失败: key={}", key, e);
            return false;
        }
    }

    public long deleteKeys(String pattern) {
        try {
            String effectivePattern = (pattern == null || pattern.isEmpty()) ? "*" : pattern;
            return withConnection((conn, cmd) -> {
                // KEYS → SCAN + 分批 DEL。
                // 一次性 KEYS 会把整个键空间阻塞住；分批删除还能避免单条 DEL 参数过长。
                List<String> keys = scanKeys(cmd, effectivePattern, DELETE_KEY_CAP);
                long deleted = 0;
                for (int i = 0; i < keys.size(); i += 500) {
                    List<String> batch = keys.subList(i, Math.min(i + 500, keys.size()));
                    deleted += cmd.del(batch.toArray(new String[0]));
                }
                return deleted;
            });
        } catch (Exception e) {
            log.error("批量删除键失败: pattern={}", pattern, e);
            return 0;
        }
    }

    public boolean setExpire(String key, long expire) {
        try {
            return withConnection((conn, cmd) -> cmd.expire(key, expire));
        } catch (Exception e) {
            log.error("设置 TTL 失败: key={}, expire={}", key, expire, e);
            return false;
        }
    }

    public boolean renameKey(String oldKey, String newKey) {
        try {
            return withConnection((conn, cmd) -> {
                String val = cmd.get(oldKey);
                if (val == null) return false;
                long ttl = cmd.ttl(oldKey);
                cmd.set(newKey, val);
                if (ttl > 0) cmd.expire(newKey, ttl);
                cmd.del(oldKey);
                return true;
            });
        } catch (Exception e) {
            log.error("重命名键失败: oldKey={}, newKey={}", oldKey, newKey, e);
            return false;
        }
    }

    public boolean exists(String key) {
        try {
            return withConnection((conn, cmd) -> cmd.exists(key) > 0);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean addListElement(String key, String value) {
        try {
            return withConnection((conn, cmd) -> {
                cmd.rpush(key, value);
                return true;
            });
        } catch (Exception e) {
            log.error("添加 List 元素失败: key={}", key, e);
            return false;
        }
    }

    public boolean addSetElement(String key, String value) {
        try {
            return withConnection((conn, cmd) -> {
                cmd.sadd(key, value);
                return true;
            });
        } catch (Exception e) {
            log.error("添加 Set 元素失败: key={}", key, e);
            return false;
        }
    }

    public boolean addZSetElement(String key, String value, double score) {
        return setHashValue(key, value, String.valueOf(score));
    }

    public boolean deleteZSetElement(String key, String value) {
        return deleteHashField(key, value);
    }

    public boolean deleteHashField(String key, String field) {
        try {
            return withConnection((conn, cmd) -> cmd.hdel(key, field) > 0);
        } catch (Exception e) {
            log.error("删除 Hash 字段失败: key={}, field={}", key, field, e);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public boolean deleteListElement(String key, String value) {
        try {
            return withConnection((conn, cmd) -> cmd.lrem(key, 1, value) > 0);
        } catch (Exception e) {
            log.error("删除 List 元素失败: key={}", key, e);
            return false;
        }
    }

    public boolean deleteSetElement(String key, String value) {
        try {
            return withConnection((conn, cmd) -> cmd.srem(key, value) > 0);
        } catch (Exception e) {
            log.error("删除 Set 元素失败: key={}", key, e);
            return false;
        }
    }

    // ─────────────────────────────────────────
    // LUA 脚本
    // ─────────────────────────────────────────

    public Map<String, Object> executeScript(String script, List<String> keys, List<String> args) {
        Map<String, Object> result = new LinkedHashMap<>();
        StatefulRedisConnection<String, String> conn = null;
        try {
            conn = redisClient.connect();
            RedisCommands<String, String> cmd = conn.sync();
            String resultStr = cmd.scriptLoad(script);
            result.put("success", true);
            result.put("result", resultStr);
            result.put("type", resultStr == null ? "nil" : "string");
        } catch (Exception e) {
            log.error("执行 LUA 脚本失败: {}", script, e);
            result.put("success", false);
            result.put("error", e.getMessage());
        } finally {
            if (conn != null) {
                try { conn.close(); } catch (Exception ignored) {}
            }
        }
        return result;
    }

    // ─────────────────────────────────────────
    // 导入导出
    // ─────────────────────────────────────────

    public String exportKeys(String pattern, int limit) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"version\":\"1.0\",\"exportTime\":\"");
        sb.append(new Date()).append("\",\"pattern\":\"");
        sb.append(pattern).append("\",\"keys\":[\n");

        try {
            // KEYS → SCAN，且只取导出上限内的键，避免导出把整个键空间先拉进内存。
            Collection<String> keys = withConnection((conn, cmd) -> {
                List<String> k = scanKeys(cmd, pattern == null || pattern.isEmpty() ? "*" : pattern, limit);
                List<String> sorted = new ArrayList<>(k);
                Collections.sort(sorted);
                return sorted;
            });
            int count = 0;
            boolean first = true;
            for (String key : keys) {
                if (count++ >= limit) break;
                if (!first) sb.append(",\n");
                first = false;

                Map<String, Object> info = getKeyInfo(key);
                Map<String, Object> val = getValue(key);
                sb.append("  {");
                sb.append("\"key\":\"").append(escapeJson(key)).append("\",");
                sb.append("\"type\":\"").append(info.get("type")).append("\",");
                sb.append("\"ttl\":").append(info.get("ttl")).append(",");
                Object value = val.get("value");
                if (value instanceof String s) {
                    sb.append("\"value\":\"").append(escapeJson(s)).append("\"");
                } else if (value instanceof List<?> list) {
                    sb.append("\"value\":[");
                    for (int i = 0; i < list.size(); i++) {
                        if (i > 0) sb.append(",");
                        sb.append("\"").append(escapeJson(String.valueOf(list.get(i)))).append("\"");
                    }
                    sb.append("]");
                } else if (value instanceof Map<?, ?> map) {
                    sb.append("\"value\":{");
                    boolean fi = true;
                    for (Map.Entry<?, ?> e2 : map.entrySet()) {
                        if (!fi) sb.append(",");
                        fi = false;
                        sb.append("\"").append(escapeJson(String.valueOf(e2.getKey()))).append("\":\"");
                        sb.append(escapeJson(String.valueOf(e2.getValue()))).append("\"");
                    }
                    sb.append("}");
                } else {
                    sb.append("\"value\":\"").append(value != null ? escapeJson(value.toString()) : "").append("\"");
                }
                sb.append("}");
            }
        } catch (Exception e) {
            log.warn("导出过程中出现错误，继续生成部分数据: {}", e.getMessage());
        }
        sb.append("\n]}");
        return sb.toString();
    }

    public Map<String, Object> importKeys(String jsonData, boolean overwrite) {
        Map<String, Object> result = new LinkedHashMap<>();
        int imported = 0, skipped = 0, failed = 0;
        try {
            // 简单解析 JSON（避免引入额外依赖）
            List<Map<String, String>> items = parseSimpleJsonKeys(jsonData);
            for (Map<String, String> item : items) {
                try {
                    String key = item.get("key");
                    String value = item.get("value");
                    String ttlStr = item.get("ttl");
                    if (key == null || key.isEmpty()) { failed++; continue; }
                    if (!overwrite && exists(key)) { skipped++; continue; }
                    Long ttl = (ttlStr != null && !ttlStr.isEmpty()) ? Long.parseLong(ttlStr) : null;
                    setValue(key, value != null ? value : "", ttl);
                    imported++;
                } catch (Exception e) {
                    log.warn("导入键失败: {}", item.get("key"), e);
                    failed++;
                }
            }
        } catch (Exception e) {
            log.error("导入 Redis 数据失败", e);
            result.put("success", false);
            result.put("error", e.getMessage());
            return result;
        }
        result.put("success", true);
        result.put("imported", imported);
        result.put("skipped", skipped);
        result.put("failed", failed);
        return result;
    }

    /**
     * 简单 JSON 解析（处理 {"keys":[{...},{...}]} 格式）
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, String>> parseSimpleJsonKeys(String json) {
        List<Map<String, String>> result = new ArrayList<>();
        int keysStart = json.indexOf("\"keys\"");
        if (keysStart < 0) return result;
        int arrayStart = json.indexOf('[', keysStart);
        int arrayEnd = json.lastIndexOf(']');
        if (arrayStart < 0 || arrayEnd < 0) return result;

        String arrayContent = json.substring(arrayStart + 1, arrayEnd);
        int depth = 0;
        StringBuilder current = new StringBuilder();
        Map<String, String> currentObj = new LinkedHashMap<>();
        String currentKey = null;

        for (int i = 0; i < arrayContent.length(); i++) {
            char c = arrayContent.charAt(i);
            if (c == '{') {
                depth++;
                current = new StringBuilder();
                currentObj.clear();
                currentKey = null;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    current.append(c);
                    parseJsonObject(current.toString(), currentObj);
                    result.add(new LinkedHashMap<>(currentObj));
                    current = new StringBuilder();
                }
            } else if (depth == 1) {
                current.append(c);
            }
        }
        return result;
    }

    private void parseJsonObject(String objStr, Map<String, String> map) {
        int i = 0;
        while (i < objStr.length()) {
            while (i < objStr.length() && !Character.isLetter(objStr.charAt(i))) i++;
            if (i >= objStr.length()) break;
            // 找到 key
            if (objStr.charAt(i) != '"') break;
            int keyStart = i + 1;
            int keyEnd = objStr.indexOf('"', keyStart);
            if (keyEnd < 0) break;
            String key = objStr.substring(keyStart, keyEnd);
            i = keyEnd + 1;
            while (i < objStr.length() && objStr.charAt(i) != ':') i++;
            i++;
            while (i < objStr.length() && Character.isWhitespace(objStr.charAt(i))) i++;
            if (i >= objStr.length()) break;
            char next = objStr.charAt(i);
            String value;
            if (next == '"') {
                int valStart = i + 1;
                int valEnd = valStart;
                while (valEnd < objStr.length()) {
                    if (objStr.charAt(valEnd) == '"' && valEnd > i + 1) {
                        // 检查转义
                        int backslashes = 0;
                        int check = valEnd - 1;
                        while (check >= valStart && objStr.charAt(check) == '\\') {
                            backslashes++;
                            check--;
                        }
                        if (backslashes % 2 == 0) break;
                    }
                    valEnd++;
                }
                value = objStr.substring(valStart, valEnd);
                i = valEnd + 1;
            } else if (next == 'n' && objStr.substring(i).startsWith("null")) {
                value = "";
                i += 4;
            } else {
                int valEnd = i;
                while (valEnd < objStr.length() && objStr.charAt(valEnd) != ',' && objStr.charAt(valEnd) != '}') valEnd++;
                value = objStr.substring(i, valEnd).trim();
                i = valEnd;
            }
            map.put(key, unescapeJson(value));
            while (i < objStr.length() && objStr.charAt(i) != ',') i++;
            i++;
        }
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private String unescapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(++i);
                switch (next) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    default: sb.append('\\'); sb.append(next); break;
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    // ─────────────────────────────────────────
    // 工具方法
    // ─────────────────────────────────────────

    /**
     * 执行 Redis 原生命令
     * <p>
     * 使用 RedisClient 直连（String 编解码），按命令类型选择 Lettuce 高层 API。
     */
    public String executeCommand(String commandLine) {
        try {
            String[] tokens = parseCommandArgs(commandLine);
            if (tokens.length == 0) {
                return "";
            }
            // 改用共享连接。原实现每条命令都新建并关闭连接，
            // 键信息接口（TYPE/TTL/STRLEN/预览）一次请求就要 200+ 次建连，是 40s 的主因。
            String cmdName = tokens[0].toUpperCase(Locale.ROOT);
            return executeNativeCommand(connection().sync(), cmdName, tokens);
        } catch (Exception e) {
            log.warn("Redis 命令执行失败: {} - {}", commandLine, e.getMessage());
            return "(error) " + e.getMessage();
        }
    }
    private String executeNativeCommand(RedisCommands<String, String> cmd, String cmdName, String[] tokens) {
        switch (cmdName) {
            case "PING": {
                String r = cmd.ping();
                return r != null ? r : "";
            }
            case "INFO": {
                String r = tokens.length > 1 ? cmd.info(tokens[1]) : cmd.info();
                return r != null ? r : "";
            }
            case "DBSIZE":
                return String.valueOf(cmd.dbsize());
            case "KEYS": {
                if (tokens.length < 2) return "";
                java.util.List<String> keys = cmd.keys(tokens[1]);
                return joinStringCollection(keys);
            }
            case "TYPE": {
                if (tokens.length < 2) return "unknown";
                return cmd.type(tokens[1]).toString();
            }
            case "TTL": {
                if (tokens.length < 2) return "-2";
                return String.valueOf(cmd.ttl(tokens[1]));
            }
            case "PTTL": {
                if (tokens.length < 2) return "-2";
                return String.valueOf(cmd.pttl(tokens[1]));
            }
            case "EXISTS": {
                if (tokens.length < 2) return "0";
                long count = 0;
                for (int i = 1; i < tokens.length; i++) {
                    if (cmd.exists(tokens[i]) > 0) count++;
                }
                return String.valueOf(count);
            }
            case "DUMP": {
                if (tokens.length < 2) return "";
                byte[] serialized = cmd.dump(tokens[1]);
                if (serialized == null) return "";
                return java.util.Base64.getEncoder().encodeToString(serialized);
            }
            case "GET": {
                if (tokens.length < 2) return "";
                String s = cmd.get(tokens[1]);
                return s != null ? s : "";
            }
            case "GETRANGE":
            case "SUBSTR": {
                if (tokens.length < 4) return "";
                String s = cmd.getrange(tokens[1], Long.parseLong(tokens[2]), Long.parseLong(tokens[3]));
                return s != null ? s : "";
            }
            case "STRLEN":
                return tokens.length < 2 ? "0" : String.valueOf(cmd.strlen(tokens[1]));
            case "LLEN":
                return tokens.length < 2 ? "0" : String.valueOf(cmd.llen(tokens[1]));
            case "SCARD":
                return tokens.length < 2 ? "0" : String.valueOf(cmd.scard(tokens[1]));
            case "SRANDMEMBER": {
                if (tokens.length < 2) return "";
                List<String> members;
                if (tokens.length >= 3) {
                    members = cmd.srandmember(tokens[1], Long.parseLong(tokens[2]));
                } else {
                    String m = cmd.srandmember(tokens[1]);
                    members = m != null ? List.of(m) : List.of();
                }
                return joinStringCollection(members);
            }
            case "ZCARD":
                return tokens.length < 2 ? "0" : String.valueOf(cmd.zcard(tokens[1]));
            case "HLEN":
                return tokens.length < 2 ? "0" : String.valueOf(cmd.hlen(tokens[1]));
            case "SMEMBERS": {
                if (tokens.length < 2) return "";
                java.util.Set<String> members = cmd.smembers(tokens[1]);
                return joinStringCollection(members);
            }
            case "HGETALL": {
                if (tokens.length < 2) return "";
                return joinStringMap(cmd.hgetall(tokens[1]));
            }
            case "HKEYS": {
                if (tokens.length < 2) return "";
                java.util.List<String> keys = cmd.hkeys(tokens[1]);
                return joinStringCollection(keys);
            }
            case "HVALS": {
                if (tokens.length < 2) return "";
                java.util.List<String> vals = cmd.hvals(tokens[1]);
                return joinStringCollection(vals);
            }
            case "LRANGE": {
                if (tokens.length < 4) return "";
                java.util.List<String> items = cmd.lrange(tokens[1], Long.parseLong(tokens[2]), Long.parseLong(tokens[3]));
                return joinStringCollection(items);
            }
            case "ZRANGE":
            case "ZREVRANGE": {
                if (tokens.length < 4) return "";
                java.util.List<io.lettuce.core.ScoredValue<String>> items;
                if ("ZRANGE".equals(cmdName)) {
                    items = cmd.zrangeWithScores(tokens[1], Long.parseLong(tokens[2]), Long.parseLong(tokens[3]));
                } else {
                    items = cmd.zrevrangeWithScores(tokens[1], Long.parseLong(tokens[2]), Long.parseLong(tokens[3]));
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < items.size(); i++) {
                    if (i > 0) sb.append("\n");
                    sb.append(items.get(i).getScore()).append(":").append(items.get(i).getValue());
                }
                return sb.toString();
            }
            case "CONFIG": {
                if (tokens.length >= 3 && "GET".equalsIgnoreCase(tokens[1])) {
                    return joinKeyValues(cmd.configGet(tokens[2]));
                }
                if (tokens.length >= 4 && "SET".equalsIgnoreCase(tokens[1])) {
                    String r = cmd.configSet(tokens[2], tokens[3]);
                    return r != null ? r : "OK";
                }
                return "";
            }
            case "CLIENT": {
                if (tokens.length >= 2 && "LIST".equalsIgnoreCase(tokens[1])) {
                    String r = cmd.clientList();
                    return r != null ? r : "";
                }
                return "";
            }
            case "EVAL":
            case "EVALSHA": {
                // 开发时间：2026-09-07
                // 作者：chenweihua
                // 安全加固：禁用Redis EVAL/EVALSHA命令，修复SEC-H4漏洞
                // 原因：允许执行任意Lua脚本存在安全风险，可能实现写文件RCE
                // 实现：直接拒绝EVAL/EVALSHA命令，返回安全错误信息
                log.warn("[Security] Redis EVAL/EVALSHA命令被禁用，拒绝执行: cmdName={}", cmdName);
                return "(error) ERR EVAL commands are disabled for security reasons";
            }
            case "SLOWLOG": {
                if (tokens.length >= 2 && "LEN".equalsIgnoreCase(tokens[1])) {
                    return String.valueOf(cmd.slowlogLen());
                }
                if (tokens.length >= 2 && "RESET".equalsIgnoreCase(tokens[1])) {
                    return cmd.slowlogReset();
                }
                if (tokens.length >= 3 && "GET".equalsIgnoreCase(tokens[1])) {
                    return cmd.slowlogGet(Integer.parseInt(tokens[2])).toString();
                }
                return cmd.slowlogGet().toString();
            }
            case "DEBUG":
                return "(error) DEBUG command disabled";
            case "SHUTDOWN":
                return "(error) SHUTDOWN command disabled";
            case "FLUSHDB":
            case "FLUSHALL":
                return "(error) FLUSH command disabled for safety";
            case "BGREWRITEAOF":
            case "BGSAVE":
            case "SAVE":
                return "(error) Persistence commands disabled";
            case "MIGRATE":
            case "MOVE":
            case "SWAPDB":
                return "(error) Cluster-related commands disabled";
            default: {
                try {
                    CommandArgs<String, String> args = new CommandArgs<>(io.lettuce.core.codec.StringCodec.UTF8);
                    for (int i = 1; i < tokens.length; i++) {
                        args.add(tokens[i]);
                    }
                    Object r = cmd.dispatch(
                        CommandType.valueOf(cmdName),
                        new StatusOutput<>(io.lettuce.core.codec.StringCodec.UTF8),
                        args
                    );
                    if (r instanceof String) return (String) r;
                    return r != null ? r.toString() : "";
                } catch (Exception e) {
                    log.warn("Redis 命令执行失败: {} - {}", tokens[0], e.getMessage());
                    return "(error) " + e.getMessage();
                }
            }
        }
    }

    private String joinKeyValues(java.util.Map<String, String> map) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (java.util.Map.Entry<String, String> e : map.entrySet()) {
            if (!first) sb.append("\n");
            first = false;
            sb.append(e.getKey()).append(" ").append(e.getValue());
        }
        return sb.toString();
    }

    private String joinStringCollection(java.util.Collection<String> coll) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (String s : coll) {
            if (!first) sb.append("\n");
            first = false;
            sb.append(s);
        }
        return sb.toString();
    }

    private String joinStringMap(java.util.Map<String, String> map) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (java.util.Map.Entry<String, String> e : map.entrySet()) {
            if (!first) sb.append("\n");
            first = false;
            sb.append(e.getKey()).append(":").append(e.getValue());
        }
        return sb.toString();
    }

    private String[] parseCommandArgs(String line) {
        List<String> tokens = new ArrayList<>();
        boolean inQuote = false, inApostrophe = false;
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"' && !inApostrophe) inQuote = !inQuote;
            else if (c == '\'' && !inQuote) inApostrophe = !inApostrophe;
            else if (c == ' ' && !inQuote && !inApostrophe) {
                if (current.length() > 0) { tokens.add(current.toString()); current = new StringBuilder(); }
            } else current.append(c);
        }
        if (current.length() > 0) tokens.add(current.toString());
        return tokens.toArray(new String[0]);
    }

    private Map<String, String> parseInfoString(String info) {
        Map<String, String> map = new LinkedHashMap<>();
        if (info == null || info.isEmpty()) return map;
        for (String line : info.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            int idx = line.indexOf(':');
            if (idx > 0) map.put(line.substring(0, idx).trim(), line.substring(idx + 1).trim());
        }
        return map;
    }

    private long parseLong(String val, long def) {
        if (val == null || val.isEmpty()) return def;
        try { return Long.parseLong(val.replaceAll("[^0-9.-]", "")); } catch (Exception e) { return def; }
    }

    // ── 值预览生成（仅读取少量数据，不触发 Kryo 错误） ──
    private static final int PREVIEW_MAX_LEN = 50;

    private String generateStringPreview(String key) {
        try {
            String val = executeCommand("GET " + key);
            if (val == null || val.startsWith("(error)")) return "-";
            return truncate(val, PREVIEW_MAX_LEN);
        } catch (Exception e) {
            return "-";
        }
    }

    private String generateListPreview(String key, long total) {
        try {
            // 只取前 2 个元素
            String lr = executeCommand("LRANGE " + key + " 0 1");
            if (lr == null || lr.startsWith("(error)") || lr.isEmpty()) return "-";
            String[] lines = lr.split("\n");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) sb.append(" | ");
                sb.append(truncate(lines[i], 20));
            }
            if (total > 2) sb.append(" +").append(total - 2).append("...");
            return sb.toString();
        } catch (Exception e) {
            return "-";
        }
    }

    private String generateSetPreview(String key) {
        try {
            // SRANDMEMBER 不删除元素，仅随机采样
            String sm = executeCommand("SRANDMEMBER " + key + " 2");
            if (sm == null || sm.startsWith("(error)") || sm.isEmpty()) return "-";
            String[] lines = sm.split("\n");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) sb.append(" | ");
                sb.append(truncate(lines[i], 20));
            }
            return sb.toString();
        } catch (Exception e) {
            return "-";
        }
    }

    private String generateHashPreview(String key) {
        try {
            String hgetall = executeCommand("HGETALL " + key);
            if (hgetall == null || hgetall.startsWith("(error)") || hgetall.isEmpty()) return "-";
            String[] lines = hgetall.split("\n");
            StringBuilder sb = new StringBuilder();
            int count = 0;
            for (int i = 0; i < lines.length - 1 && count < 2; i += 2) {
                if (count > 0) sb.append(", ");
                sb.append(truncate(lines[i], 15)).append(":").append(truncate(lines[i + 1], 15));
                count++;
            }
            long totalFields = lines.length / 2;
            if (totalFields > 2) sb.append(" +").append(totalFields - 2).append("...");
            return sb.toString();
        } catch (Exception e) {
            return "-";
        }
    }

    private String generateZSetPreview(String key) {
        try {
            String zr = executeCommand("ZRANGE " + key + " 0 1 WITHSCORES");
            if (zr == null || zr.startsWith("(error)") || zr.isEmpty()) return "-";
            String[] lines = zr.split("\n");
            StringBuilder sb = new StringBuilder();
            int count = 0;
            for (int i = 0; i < lines.length - 1 && count < 2; i += 2) {
                if (count > 0) sb.append(", ");
                sb.append(truncate(lines[i], 15)).append(":").append(lines[i + 1]);
                count++;
            }
            return sb.toString();
        } catch (Exception e) {
            return "-";
        }
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return "";
        if (s.length() <= maxLen) return s;
        return s.substring(0, maxLen) + "...";
    }

    /**
     * 批量执行只读 Redis 操作。
     *
     * <p>：改为复用共享连接，不再「一次操作一条连接」。
     * 连接由 {@link #connection()} 统一管理与重建，这里不关闭。
     */
    private <T> T withConnection(java.util.function.BiFunction<StatefulRedisConnection<String, String>, RedisCommands<String, String>, T> action) {
        try {
            StatefulRedisConnection<String, String> conn = connection();
            return action.apply(conn, conn.sync());
        } catch (Exception e) {
            log.warn("Lettuce 操作失败: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    /**
     * 按 pattern 游标扫描键（SCAN，非 KEYS）。
     *
     * <p>：{@code KEYS} 是 O(N) 单线程阻塞命令，键空间越大阻塞越久，
     * 期间所有业务读写（登录态、缓存）全部排队。统一改用 SCAN，按批返回、不阻塞；
     * {@code cap} 是内存保护上限——监控页只需要一页数据，没必要把几十万个键全收进堆。
     *
     * @param cmd     已建立的命令通道
     * @param pattern 匹配模式
     * @param cap     最多收集多少个键
     */
    private List<String> scanKeys(RedisCommands<String, String> cmd, String pattern, int cap) {
        List<String> keys = new ArrayList<>();
        io.lettuce.core.ScanArgs args = io.lettuce.core.ScanArgs.Builder.matches(pattern).limit(1000);
        io.lettuce.core.KeyScanCursor<String> cursor = cmd.scan(io.lettuce.core.ScanCursor.INITIAL, args);
        keys.addAll(cursor.getKeys());
        while (!cursor.isFinished() && keys.size() < cap) {
            cursor = cmd.scan(cursor, args);
            keys.addAll(cursor.getKeys());
        }
        return keys.size() > cap ? keys.subList(0, cap) : keys;
    }

    private List<Map<String, Object>> parseCommandStats(Map<String, String> infoMap) {
        List<Map<String, Object>> stats = new ArrayList<>();
        infoMap.forEach((k, v) -> {
            if (k.startsWith("cmdstat_")) {
                String cmd = k.substring("cmdstat_".length());
                long calls = 0, usec = 0;
                for (String pair : v.split(",")) {
                    if (pair.startsWith("calls=")) calls = Long.parseLong(pair.substring(6));
                    if (pair.startsWith("usec=")) usec = Long.parseLong(pair.substring(5));
                }
                final long finalCalls = calls;
                final long finalUsec = usec;
                stats.add(new java.util.HashMap<String, Object>() {{ put("name", cmd); put("calls", finalCalls); put("usec", finalUsec); }});
            }
        });
        stats.sort(new java.util.Comparator<Map<String, Object>>() {
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                return Long.compare((Long) b.get("calls"), (Long) a.get("calls"));
            }
        });
        return stats.isEmpty() ? Collections.emptyList() : stats;
    }

    private String getEncoding(String type) {
        switch (type) {
            case "string": return "raw";
            case "list": return "linkedlist";
            case "set": return "hashtable";
            case "hash": return "ziplist";
            case "zset": return "skiplist";
            default: return "unknown";
        }
    }

    private String formatTtl(long ttl) {
        if (ttl < 0) return ttl == -1 ? "永不过期" : "无 TTL";
        if (ttl < 60000) return (ttl / 1000) + "秒";
        if (ttl < 3600000) return (ttl / 60000) + "分钟";
        if (ttl < 86400000) return (ttl / 3600000) + "小时";
        return (ttl / 86400000) + "天";
    }

    private String formatBytes(long bytes) {
        if (bytes < 0) bytes = 0;
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", bytes / (1024.0 * 1024));
        return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
    }

    private String formatUptime(long uptimeSeconds) {
        if (uptimeSeconds <= 0) return "0天";
        long days = uptimeSeconds / 86400;
        long hours = (uptimeSeconds % 86400) / 3600;
        long minutes = (uptimeSeconds % 3600) / 60;
        long seconds = uptimeSeconds % 60;
        if (days > 0) {
            return String.format("%d天%d时%d分", days, hours, minutes);
        } else if (hours > 0) {
            return String.format("%d时%d分%d秒", hours, minutes, seconds);
        } else if (minutes > 0) {
            return String.format("%d分%d秒", minutes, seconds);
        } else {
            return String.format("%d秒", seconds);
        }
    }

}
