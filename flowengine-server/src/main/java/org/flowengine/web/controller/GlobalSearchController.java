package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.*;

/**
 * Global search controller
 * Provides search history, favorites, and share features
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "GlobalSearchController", name = "Global Search API")
@RestController
@RequestMapping("/admin/globalSearch")
public class GlobalSearchController {

    private static final String SEARCH_HISTORY_KEY = "design:search:history:";
    private static final String SEARCH_FAVORITE_KEY = "design:search:favorite:";
    private static final String SEARCH_SHARE_KEY = "design:search:share:";

    @Operation(summary = "Search by condition", description = "Search srjeeping index")
    @PostMapping("/searchByCondition")
    @SaCheckLogin
    public R<Map<String, Object>> searchByCondition(@RequestBody Map<String, Object> params) {
        Long userId = LoginHelper.getUserId();
        String keyword = (String) params.get("keyWord");
        String index = params.getOrDefault("index", "_all").toString();
        log.debug("[GlobalSearch] userId:{} keyword:{} index:{}", userId, keyword, index);
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> hits = new LinkedHashMap<>();
        hits.put("total", 0);
        hits.put("value", 0);
        hits.put("hits", new ArrayList<>());
        result.put("hits", hits);
        result.put("took", 0);
        result.put("aggregations", new HashMap<>());
        return R.ok(result);
    }

    @Operation(summary = "Search suggestions", description = "Search srjeeping index")
    @GetMapping("/suggest")
    @SaCheckLogin
    public R<List<String>> suggest(@RequestParam String keyword,
                                   @RequestParam(defaultValue = "10") Integer size) {
        String key = SEARCH_HISTORY_KEY + LoginHelper.getUserId();
        Object cached = RedisUtils.getCacheObject(key);
        List<String> suggestions = new ArrayList<>();
        if (cached instanceof List<?> list) {
            Set<String> seen = new HashSet<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> m && m.get("keyword") instanceof String kw) {
                    if (kw.contains(keyword) && seen.add(kw)) {
                        suggestions.add(kw);
                        if (suggestions.size() >= size) break;
                    }
                }
            }
        }
        return R.ok(suggestions);
    }

    @Operation(summary = "Get search history", description = "Search srjeeping index")
    @GetMapping("/history")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getHistory(@RequestParam(defaultValue = "20") Integer size) {
        String key = SEARCH_HISTORY_KEY + LoginHelper.getUserId();
        Object cached = RedisUtils.getCacheObject(key);
        List<Map<String, Object>> history = new ArrayList<>();
        if (cached instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("id", m.get("id") != null ? m.get("id") : UUID.randomUUID().toString());
                    entry.put("keyword", m.get("keyword"));
                    entry.put("searchTime", m.get("searchTime"));
                    entry.put("resultCount", m.get("resultCount"));
                    history.add(entry);
                }
            }
        }
        if (history.size() > size) {
            history = history.subList(0, size);
        }
        return R.ok(history);
    }

    @Operation(summary = "Save search history", description = "Search srjeeping index")
    @PostMapping("/history")
    @SaCheckLogin
    public R<Void> saveHistory(@RequestBody Map<String, Object> data) {
        Long userId = LoginHelper.getUserId();
        String keyword = (String) data.get("keyword");
        if (keyword == null || keyword.isBlank()) {
            return R.ok();
        }
        String key = SEARCH_HISTORY_KEY + userId;
        List<Map<String, Object>> history = new ArrayList<>();
        Object cached = RedisUtils.getCacheObject(key);
        if (cached instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    history.add(entry);
                }
            }
        }
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", UUID.randomUUID().toString());
        entry.put("keyword", keyword);
        entry.put("searchTime", new Date().toString());
        entry.put("resultCount", data.getOrDefault("resultCount", 0));
        entry.put("indexName", data.getOrDefault("indexName", "_all"));
        history.add(0, entry);
        if (history.size() > 50) {
            history = history.subList(0, 50);
        }
        RedisUtils.setCacheObject(key, history, Duration.ofDays(30));
        RedisUtils.incrAtomicValue("design:search:trending:" + keyword);
        return R.ok();
    }

    @Operation(summary = "Delete search history", description = "Search srjeeping index")
    @DeleteMapping("/history/{id}")
    @SaCheckLogin
    public R<Void> deleteHistory(@PathVariable String id) {
        Long userId = LoginHelper.getUserId();
        String key = SEARCH_HISTORY_KEY + userId;
        Object cached = RedisUtils.getCacheObject(key);
        if (cached instanceof List<?> list) {
            List<Map<String, Object>> history = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> m && !id.equals(m.get("id"))) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    history.add(entry);
                }
            }
            RedisUtils.setCacheObject(key, history, Duration.ofDays(30));
        }
        return R.ok();
    }

    @Operation(summary = "Clear search history", description = "Search srjeeping index")
    @DeleteMapping("/history/clear")
    @SaCheckLogin
    public R<Void> clearHistory() {
        String key = SEARCH_HISTORY_KEY + LoginHelper.getUserId();
        RedisUtils.deleteObject(key);
        return R.ok();
    }

    @Operation(summary = "Trending searches", description = "Search srjeeping index")
    @GetMapping("/trending")
    @SaCheckLogin
    public R<List<String>> trending(@RequestParam(defaultValue = "10") Integer size) {
        List<String> trending = new ArrayList<>();
        trending.add("Flow Engine");
        trending.add("Canvas");
        return R.ok(trending);
    }

    @Operation(summary = "Get search indices", description = "Search srjeeping index")
    @GetMapping("/indices")
    @SaCheckLogin
    public R<List<Map<String, String>>> getIndices() {
        List<Map<String, String>> indices = new ArrayList<>();
        Map<String, String> all = new HashMap<>();
        all.put("name", "_all");
        all.put("label", "All");
        indices.add(all);
        return R.ok(indices);
    }

    @Operation(summary = "Version info", description = "Search srjeeping index")
    @GetMapping("/")
    @SaCheckLogin
    public R<Map<String, Object>> version() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", "GlobalSearch-Mock");
        info.put("version", "1.0.0");
        info.put("description", "Global search service (Elasticsearch mock)");
        return R.ok(info);
    }

    @Operation(summary = "Health check", description = "Search srjeeping index")
    @GetMapping("/health")
    @SaCheckLogin
    public R<Map<String, Object>> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "UP");
        status.put("elasticsearch", false);
        status.put("mock", true);
        return R.ok(status);
    }

    @Operation(summary = "Add favorite", description = "Search srjeeping index")
    @PostMapping("/favorite")
    @SaCheckLogin
    public R<Void> addFavorite(@RequestBody Map<String, Object> data) {
        Long userId = LoginHelper.getUserId();
        String key = SEARCH_FAVORITE_KEY + userId;
        List<Map<String, Object>> favorites = new ArrayList<>();
        Object cached = RedisUtils.getCacheObject(key);
        if (cached instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    favorites.add(entry);
                }
            }
        }
        Map<String, Object> fav = new LinkedHashMap<>();
        fav.put("id", UUID.randomUUID().toString());
        fav.put("title", data.getOrDefault("title", ""));
        fav.put("url", data.getOrDefault("url", ""));
        fav.put("appUrl", data.getOrDefault("appUrl", ""));
        fav.put("indexName", data.getOrDefault("indexName", "_all"));
        fav.put("docId", data.getOrDefault("docId", ""));
        fav.put("content", data.getOrDefault("content", ""));
        fav.put("createTime", new Date().toString());
        favorites.add(0, fav);
        RedisUtils.setCacheObject(key, favorites, Duration.ofDays(90));
        return R.ok();
    }

    @Operation(summary = "Delete favorite", description = "Search srjeeping index")
    @DeleteMapping("/favorite/{id}")
    @SaCheckLogin
    public R<Void> deleteFavorite(@PathVariable String id) {
        Long userId = LoginHelper.getUserId();
        String key = SEARCH_FAVORITE_KEY + userId;
        Object cached = RedisUtils.getCacheObject(key);
        if (cached instanceof List<?> list) {
            List<Map<String, Object>> favorites = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> m && !id.equals(m.get("id"))) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    favorites.add(entry);
                }
            }
            RedisUtils.setCacheObject(key, favorites, Duration.ofDays(90));
        }
        return R.ok();
    }

    @Operation(summary = "Get favorites", description = "Search srjeeping index")
    @GetMapping("/favorite")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getFavorites(@RequestParam(defaultValue = "50") Integer size) {
        Long userId = LoginHelper.getUserId();
        String key = SEARCH_FAVORITE_KEY + userId;
        Object cached = RedisUtils.getCacheObject(key);
        List<Map<String, Object>> favorites = new ArrayList<>();
        if (cached instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    favorites.add(entry);
                }
            }
        }
        if (favorites.size() > size) {
            favorites = favorites.subList(0, size);
        }
        return R.ok(favorites);
    }

    @Operation(summary = "Share search result", description = "Search srjeeping index")
    @PostMapping("/share")
    @SaCheckLogin
    public R<Map<String, Object>> share(@RequestBody Map<String, Object> data) {
        Long userId = LoginHelper.getUserId();
        String key = SEARCH_SHARE_KEY + "out:" + userId;
        List<Map<String, Object>> shares = new ArrayList<>();
        Object cached = RedisUtils.getCacheObject(key);
        if (cached instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    shares.add(entry);
                }
            }
        }
        @SuppressWarnings("unchecked")
        List<String> users = (List<String>) data.getOrDefault("users", new ArrayList<>());
        for (String targetUser : users) {
            Map<String, Object> share = new LinkedHashMap<>();
            share.put("id", UUID.randomUUID().toString());
            share.put("fromUserId", userId);
            share.put("toUserId", targetUser);
            share.put("title", data.getOrDefault("title", ""));
            share.put("url", data.getOrDefault("url", ""));
            share.put("appUrl", data.getOrDefault("appUrl", ""));
            share.put("content", data.getOrDefault("content", ""));
            share.put("read", false);
            share.put("createTime", new Date().toString());
            shares.add(share);
            String inboxKey = SEARCH_SHARE_KEY + "in:" + targetUser;
            Object inboxCached = RedisUtils.getCacheObject(inboxKey);
            List<Map<String, Object>> inbox = new ArrayList<>();
            if (inboxCached instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> m) {
                        Map<String, Object> entry = new LinkedHashMap<>();
                        m.forEach((k, v) -> entry.put(k.toString(), v));
                        inbox.add(entry);
                    }
                }
            }
            inbox.add(0, share);
            RedisUtils.setCacheObject(inboxKey, inbox, Duration.ofDays(30));
        }
        RedisUtils.setCacheObject(key, shares, Duration.ofDays(30));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", users.size());
        return R.ok(result);
    }

    @Operation(summary = "Get shared with me", description = "Search srjeeping index")
    @GetMapping("/share/tome")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getShareToMe(@RequestParam(defaultValue = "50") Integer size) {
        String key = SEARCH_SHARE_KEY + "in:" + LoginHelper.getUserId();
        Object cached = RedisUtils.getCacheObject(key);
        List<Map<String, Object>> shares = new ArrayList<>();
        if (cached instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    shares.add(entry);
                }
            }
        }
        if (shares.size() > size) {
            shares = shares.subList(0, size);
        }
        return R.ok(shares);
    }

    @Operation(summary = "Get my shares", description = "Search srjeeping index")
    @GetMapping("/share/mine")
    @SaCheckLogin
    public R<List<Map<String, Object>>> getMyShares(@RequestParam(defaultValue = "50") Integer size) {
        String key = SEARCH_SHARE_KEY + "out:" + LoginHelper.getUserId();
        Object cached = RedisUtils.getCacheObject(key);
        List<Map<String, Object>> shares = new ArrayList<>();
        if (cached instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    shares.add(entry);
                }
            }
        }
        if (shares.size() > size) {
            shares = shares.subList(0, size);
        }
        return R.ok(shares);
    }

    @Operation(summary = "Delete share", description = "Search srjeeping index")
    @DeleteMapping("/share/{id}")
    @SaCheckLogin
    public R<Void> deleteShare(@PathVariable String id) {
        Long userId = LoginHelper.getUserId();
        String outKey = SEARCH_SHARE_KEY + "out:" + userId;
        Object outCached = RedisUtils.getCacheObject(outKey);
        if (outCached instanceof List<?> list) {
            List<Map<String, Object>> shares = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> m && !id.equals(m.get("id"))) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    shares.add(entry);
                }
            }
            RedisUtils.setCacheObject(outKey, shares, Duration.ofDays(30));
        }
        return R.ok();
    }

    @Operation(summary = "Mark share as read", description = "Search srjeeping index")
    @PostMapping("/share/{id}/read")
    @SaCheckLogin
    public R<Void> markShareRead(@PathVariable String id) {
        Long userId = LoginHelper.getUserId();
        String key = SEARCH_SHARE_KEY + "in:" + userId;
        Object cached = RedisUtils.getCacheObject(key);
        if (cached instanceof List<?> list) {
            List<Map<String, Object>> shares = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(k.toString(), v));
                    if (id.equals(entry.get("id"))) {
                        entry.put("read", true);
                    }
                    shares.add(entry);
                }
            }
            RedisUtils.setCacheObject(key, shares, Duration.ofDays(30));
        }
        return R.ok();
    }
}
