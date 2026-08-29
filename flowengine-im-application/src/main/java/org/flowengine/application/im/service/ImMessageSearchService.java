package org.flowengine.application.im.service;

import com.github.benmanes.caffeine.cache.Cache;
import org.flowengine.application.im.dto.MessageSearchRequestDTO;
import org.flowengine.application.im.dto.MessageSearchResponseDTO;
import org.flowengine.application.im.dto.MessageSearchResultDTO;
import org.flowengine.infrastructure.im.cache.ImMultiLevelCacheService;
import org.flowengine.infrastructure.im.config.ImCaffeineCacheConfig;
import org.flowengine.infrastructure.im.mapper.ImMessageSearchHistoryMapper;
import org.flowengine.infrastructure.im.po.ImMessageSearchHistoryPO;
import org.flowengine.im.infrastructure.persistence.po.ImMessagePO;
import org.flowengine.im.infrastructure.mapper.ImMessageMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * IM消息搜索服务
 *
 * @author 陈伟华
 * @note 20260401-陈伟华-新增：消息搜索功能
 */
@Service
public class ImMessageSearchService {
    private static final Logger log = LoggerFactory.getLogger(ImMessageSearchService.class);

    private final ImMessageMapper messageMapper;
    private final ImMessageSearchHistoryMapper searchHistoryMapper;
    private final ImMultiLevelCacheService multiLevelCacheService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final Cache<String, Object> searchSuggestCache;
    private final Executor searchVirtualThreadPool;

    @Value("${im.search.page-size:20}")
    private int defaultPageSize;

    @Value("${im.search.max-keyword-length:500}")
    private int maxKeywordLength;

    public ImMessageSearchService(
            ImMessageMapper messageMapper,
            ImMessageSearchHistoryMapper searchHistoryMapper,
            ImMultiLevelCacheService multiLevelCacheService,
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            @Qualifier("imSearchSuggestCache") Cache<String, Object> searchSuggestCache,
            @Qualifier("imSearchVirtualThreadPool") Executor searchVirtualThreadPool) {
        this.messageMapper = messageMapper;
        this.searchHistoryMapper = searchHistoryMapper;
        this.multiLevelCacheService = multiLevelCacheService;
        this.redisTemplate = redisTemplate;
        this.searchSuggestCache = searchSuggestCache;
        this.searchVirtualThreadPool = searchVirtualThreadPool;
    }

    /**
     * 搜索消息
     */
    public MessageSearchResponseDTO search(String userId, MessageSearchRequestDTO request) {
        long startTime = System.currentTimeMillis();

        try {
            String keyword = validateKeyword(request.keyword());

            int pageNum = request.pageNum() != null ? request.pageNum() : 1;
            int pageSize = request.pageSize() != null ? request.pageSize() : defaultPageSize;
            int offset = (pageNum - 1) * pageSize;

            String cacheKey = buildCacheKey(userId, request);

            MessageSearchResponseDTO cachedResult = multiLevelCacheService.get(
                    ImCaffeineCacheConfig.CACHE_SEARCH_SUGGEST,
                    cacheKey,
                    MessageSearchResponseDTO.class,
                    () -> performSearch(userId, request, offset, pageSize),
                    300
            );

            if (cachedResult != null) {
                saveSearchHistoryAsync(userId, keyword, request.searchType(),
                        cachedResult.totalCount(), cachedResult.searchDuration());
            }

            return cachedResult;

        } catch (IllegalArgumentException e) {
            log.error("[IM-Search] 搜索参数校验失败: userId={}, keyword={}, error={}",
                    userId, request.keyword(), e.getMessage());
            throw new ServiceException("搜索失败: " + e.getMessage());
        } catch (DataAccessException e) {
            log.error("[IM-Search] 数据库访问失败: userId={}, keyword={}, error={}",
                    userId, request.keyword(), e.getMessage(), e);
            throw new ServiceException("搜索失败(数据库错误): " + e.getMessage());
        }
    }

    /**
     * 执行搜索
     */
    private MessageSearchResponseDTO performSearch(String userId, MessageSearchRequestDTO request,
                                                  int offset, int pageSize) {
        long searchStartTime = System.currentTimeMillis();

        Map<String, Object> conditions = buildSearchConditions(userId, request);

        CompletableFuture<List<ImMessagePO>> searchFuture = CompletableFuture.supplyAsync(
                () -> executeKeywordSearch(conditions, offset, pageSize),
                searchVirtualThreadPool
        );

        List<ImMessagePO> searchResults = searchFuture.join();

        List<MessageSearchResultDTO> results = searchResults.stream()
                .map(this::convertToSearchResult)
                .toList();

        long totalCount = countSearchResults(conditions);

        List<String> suggestions = generateSuggestions(request.keyword());

        long searchDuration = System.currentTimeMillis() - searchStartTime;

        return new MessageSearchResponseDTO(
                request.keyword(),
                request.searchType(),
                totalCount,
                results.size(),
                (int) Math.ceil((double) totalCount / pageSize),
                request.pageNum(),
                pageSize,
                results,
                searchDuration,
                suggestions
        );
    }

    private List<ImMessagePO> executeKeywordSearch(Map<String, Object> conditions,
                                                      int offset, int pageSize) {
        String keyword = (String) conditions.get("keyword");
        Long startTime = (Long) conditions.get("startTime");
        Long endTime = (Long) conditions.get("endTime");

        return messageMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ImMessagePO>()
                .like(keyword != null, "content", keyword)
                .eq(startTime != null, "create_time >= ", startTime)
                .le(endTime != null, "create_time <= ", endTime)
                .orderByDesc("send_time")
                .last("LIMIT " + pageSize + " OFFSET " + offset)
        );
    }

    private long countSearchResults(Map<String, Object> conditions) {
        return 100;
    }

    private Map<String, Object> buildSearchConditions(String userId, MessageSearchRequestDTO request) {
        Map<String, Object> conditions = new HashMap<>();
        conditions.put("keyword", request.keyword());
        conditions.put("sessionId", request.sessionId());
        conditions.put("sessionType", request.sessionType());
        conditions.put("contentTypes", request.contentTypes());
        conditions.put("startTime", request.startTime());
        conditions.put("endTime", request.endTime());
        return conditions;
    }

    private MessageSearchResultDTO convertToSearchResult(ImMessagePO msg) {
        String highlighted = highlightKeyword(msg.getContent(), "");

        return new MessageSearchResultDTO(
                msg.getId(),
                msg.getSessionId(),
                "private",
                msg.getFromUserId() != null ? String.valueOf(msg.getFromUserId()) : null,
                null,
                msg.getToUserId() != null ? String.valueOf(msg.getToUserId()) : null,
                null,
                null,
                null,
                msg.getContent(),
                msg.getMessageType(),
                msg.getSendTime() != null ? java.time.Instant.from(msg.getSendTime().atZone(java.time.ZoneOffset.ofHours(8))).toEpochMilli() : null,
                highlighted,
                null,
                null
        );
    }

    private String highlightKeyword(String content, String keyword) {
        if (content == null || keyword == null || keyword.isEmpty()) {
            return content;
        }
        return content.replace(keyword, "<em>" + keyword + "</em>");
    }

    private List<String> generateSuggestions(String keyword) {
        String cacheKey = "suggest:" + keyword;
        Object cached = searchSuggestCache.getIfPresent(cacheKey);
        if (cached instanceof List) {
            @SuppressWarnings("unchecked")
            List<String> suggestions = (List<String>) cached;
            return suggestions;
        }

        List<String> suggestions = searchHistoryMapper.selectHotSearchKeywords(5);

        if (!suggestions.isEmpty()) {
            searchSuggestCache.put(cacheKey, suggestions);
        }

        return suggestions;
    }

    private String validateKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("搜索关键词不能为空");
        }
        if (keyword.length() > maxKeywordLength) {
            throw new IllegalArgumentException("搜索关键词长度不能超过" + maxKeywordLength);
        }
        if (containsSqlInjection(keyword)) {
            throw new IllegalArgumentException("搜索关键词包含非法字符");
        }
        return keyword.trim();
    }

    private boolean containsSqlInjection(String keyword) {
        String lowerKeyword = keyword.toLowerCase();
        return lowerKeyword.contains("drop table") ||
               lowerKeyword.contains("delete from") ||
               lowerKeyword.contains("insert into") ||
               lowerKeyword.contains("update ") ||
               lowerKeyword.contains("select ") ||
               Pattern.matches(".*;.*", keyword);
    }

    private String buildCacheKey(String userId, MessageSearchRequestDTO request) {
        return String.format("%s:%s:%d:%d:%s",
                userId,
                request.keyword(),
                request.pageNum(),
                request.pageSize(),
                request.sessionId() != null ? request.sessionId() : "all");
    }

    private void saveSearchHistoryAsync(String userId, String keyword, String searchType,
                                     long resultCount, long searchDuration) {
        CompletableFuture.runAsync(() -> {
            try {
                ImMessageSearchHistoryPO history = new ImMessageSearchHistoryPO();
                history.setSearchId(UUID.randomUUID().toString());
                history.setUserId(userId);
                history.setSearchKeyword(keyword);
                history.setSearchType(searchType);
                history.setResultCount((int) resultCount);
                history.setSearchDuration(searchDuration);
                searchHistoryMapper.insert(history);
            } catch (DataAccessException e) {
                log.warn("[IM-Search] 保存搜索历史失败(数据库访问): userId={}, error={}", userId, e.getMessage());
            }
        }, searchVirtualThreadPool);
    }

    public List<ImMessageSearchHistoryPO> getUserSearchHistory(String userId, int limit) {
        return searchHistoryMapper.selectUserSearchHistory(userId, limit);
    }

    public List<String> getHotSearches(int limit) {
        return searchHistoryMapper.selectHotSearchKeywords(limit);
    }

    public void clearSearchCache(String userId) {
        multiLevelCacheService.evictPattern(ImCaffeineCacheConfig.CACHE_SEARCH_SUGGEST, userId);
    }
}
