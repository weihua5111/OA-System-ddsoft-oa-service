package org.flowengine.search.application.search.service;

import cn.hutool.core.collection.CollUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.search.infrastructure.search.mapper.FeSearchHistoryMapper;
import org.flowengine.search.infrastructure.search.mapper.FeSearchTrendingMapper;
import org.flowengine.search.infrastructure.search.persistence.FeSearchHistoryPO;
import org.flowengine.search.infrastructure.search.persistence.FeSearchTrendingPO;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 搜索历史服务 - 高性能异步写入
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchHistoryService {

    private static final int MAX_HISTORY_SIZE = 50;
    private static final int MIN_KEYWORD_LENGTH = 2;

    private final FeSearchHistoryMapper historyMapper;
    private final FeSearchTrendingMapper trendingMapper;
    private final SearchCacheService cacheService;

    /**
     * 异步保存搜索历史
     */
    @Async("searchTaskExecutor")
    public CompletableFuture<Void> saveHistoryAsync(String userId, String keyword,
                                                  String sourceModule, String searchType,
                                                  int resultCount, long duration) {
        try {
            if (keyword == null || keyword.trim().length() < MIN_KEYWORD_LENGTH) {
                return CompletableFuture.completedFuture(null);
            }
            saveHistory(userId, keyword.trim(), sourceModule, searchType, resultCount, duration);
        } catch (Exception e) {
            log.error("异步保存搜索历史失败: userId={}, keyword={}", userId, keyword, e);
        }
        return CompletableFuture.completedFuture(null);
    }

    /**
     * 同步保存搜索历史
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveHistory(String userId, String keyword, String sourceModule,
                            String searchType, int resultCount, long duration) {
        FeSearchHistoryPO history = new FeSearchHistoryPO();
        history.setUserId(userId);
        history.setKeyword(keyword);
        history.setSourceModule(sourceModule);
        history.setSearchType(searchType);
        history.setResultCount(resultCount);
        history.setSearchDuration(duration);
        history.setSearchTime(LocalDateTime.now());
        history.setCreateTime(LocalDateTime.now());
        history.setDelFlag("0");
        historyMapper.insert(history);

        // 更新热门搜索
        updateTrending(keyword);

        // 清理超出数量的历史记录
        cleanupOldHistory(userId);

        // 刷新缓存
        cacheService.evictHistoryCache(userId);
    }

    /**
     * 获取用户搜索历史
     */
    public List<FeSearchHistoryPO> getUserHistory(String userId, int limit) {
        String cacheKey = "search:history:user:" + userId;
        @SuppressWarnings("unchecked")
        List<FeSearchHistoryPO> cached = cacheService.getFromCache(cacheKey, List.class);
        if (cached != null) {
            return cached;
        }

        List<FeSearchHistoryPO> history = historyMapper.selectByUserId(userId, limit);
        cacheService.putToCache(cacheKey, history, 5);
        return history;
    }

    /**
     * 获取关键词建议
     */
    public List<String> getKeywordSuggestions(String keyword, int limit) {
        String cacheKey = "search:suggest:" + keyword + ":" + limit;
        @SuppressWarnings("unchecked")
        List<String> cached = cacheService.getFromCache(cacheKey, List.class);
        if (cached != null) {
            return cached;
        }

        List<String> suggestions = historyMapper.selectKeywordSuggestions(keyword, limit);
        cacheService.putToCache(cacheKey, suggestions, 10);
        return suggestions;
    }

    /**
     * 删除单条历史
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteHistory(String userId, String historyId) {
        FeSearchHistoryPO history = historyMapper.selectById(historyId);
        if (history != null && userId.equals(history.getUserId())) {
            historyMapper.deleteById(historyId);
            cacheService.evictHistoryCache(userId);
            return true;
        }
        return false;
    }

    /**
     * 清空用户历史
     */
    @Transactional(rollbackFor = Exception.class)
    public void clearUserHistory(String userId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FeSearchHistoryPO>();
        wrapper.eq(FeSearchHistoryPO::getUserId, userId);
        historyMapper.delete(wrapper);
        cacheService.evictHistoryCache(userId);
    }

    /**
     * 更新热门搜索统计
     */
    private void updateTrending(String keyword) {
        int affected = trendingMapper.incrementSearchCount(keyword);
        if (affected == 0) {
            FeSearchTrendingPO trending = new FeSearchTrendingPO();
            trending.setKeyword(keyword);
            trending.setSearchCount(1L);
            trending.setLastSearchTime(LocalDateTime.now());
            trending.setCreateTime(LocalDateTime.now());
            trending.setDelFlag("0");
            trendingMapper.insert(trending);
        }
        cacheService.evictTrendingCache();
    }

    /**
     * 清理超出数量的历史
     */
    private void cleanupOldHistory(String userId) {
        int count = historyMapper.countByUserId(userId);
        if (count > MAX_HISTORY_SIZE) {
            historyMapper.deleteOldestByUserId(userId, MAX_HISTORY_SIZE);
        }
    }
}
