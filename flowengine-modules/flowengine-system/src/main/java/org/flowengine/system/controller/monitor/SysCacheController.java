package org.flowengine.system.controller.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.service.impl.SysRedisService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 缓存监控（{@code /monitor/cache}）。
 *
 * <p>对应前端“Redis 缓存监控”页：返回 {@code info}（INFO 原始字段）、{@code dbSize}（DBSIZE）
 * 与 {@code commandStats}（[{name, value}]，value 为命令调用次数）。
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/monitor/cache")
public class SysCacheController extends BaseController {

    private final SysRedisService redisService;

    @SaCheckPermission("monitor:cache:list")
    @GetMapping
    public R<Map<String, Object>> getCacheInfo() {
        Map<String, Object> serverInfo = redisService.getServerInfo();
        if ("error".equals(serverInfo.get("status"))) {
            return R.fail("获取 Redis 缓存信息失败: " + serverInfo.get("error"));
        }

        Map<String, Object> body = new LinkedHashMap<>();

        // INFO 原始字段（snake_case）。补齐缓存页直接展示的几个派生字段
        Map<String, Object> info = new LinkedHashMap<>();
        Object raw = serverInfo.get("rawInfo");
        if (raw instanceof Map<?, ?> rawMap) {
            rawMap.forEach((k, v) -> info.put(String.valueOf(k), v));
            // cmdstat_* 属于命令统计，不放入基础信息
            info.keySet().removeIf(key -> key.startsWith("cmdstat_"));
        }
        info.putIfAbsent("redis_version", serverInfo.getOrDefault("redisVersion", "N/A"));
        info.putIfAbsent("redis_mode", serverInfo.getOrDefault("redisMode", "standalone"));
        info.putIfAbsent("tcp_port", serverInfo.getOrDefault("tcpPort", 6379));
        info.putIfAbsent("connected_clients", serverInfo.getOrDefault("connectedClients", 0));
        info.putIfAbsent("uptime_in_days", parseUptimeDays(serverInfo.get("uptimeInSeconds")));
        info.putIfAbsent("used_memory_human", serverInfo.getOrDefault("usedMemoryHuman", "0B"));
        info.putIfAbsent("maxmemory_human", serverInfo.getOrDefault("totalMemoryHuman", "0B"));
        info.putIfAbsent("aof_enabled", "1".equals(String.valueOf(serverInfo.get("aofEnabled"))) ? "1" : "0");
        info.putIfAbsent("rdb_last_bgsave_status", serverInfo.getOrDefault("rdbSave", "N/A"));
        body.put("info", info);
        body.put("dbSize", serverInfo.getOrDefault("keyCount", 0L));

        // 命令统计：[{name, value}]，value 为调用次数
        List<Map<String, Object>> commandStats = new ArrayList<>();
        Object stats = serverInfo.get("commandStats");
        if (stats instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("name", String.valueOf(m.get("name")));
                    Object calls = m.get("calls");
                    entry.put("value", calls instanceof Number n ? n.longValue() : parseLong(calls));
                    commandStats.add(entry);
                }
            }
        }
        body.put("commandStats", commandStats);
        body.put("timestamp", System.currentTimeMillis());
        return R.ok(body);
    }

    private Object parseUptimeDays(Object uptimeSeconds) {
        long seconds = parseLong(uptimeSeconds);
        return seconds / 86400;
    }

    private long parseLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString().trim());
            } catch (Exception ignored) {
            }
        }
        return 0L;
    }
}