package org.flowengine.search.application.search.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.search.infrastructure.search.mapper.FeSearchTrendingMapper;
import org.flowengine.search.infrastructure.search.persistence.FeSearchTrendingPO;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * 搜索热门服务
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchTrendingService {

    private static final int DEFAULT_TOP_SIZE = 10;

    private final FeSearchTrendingMapper trendingMapper;
    private final SearchCacheService cacheService;

    /**
     * 获取热门搜索TOP N
     */
    public List<FeSearchTrendingPO> getTopKeywords(int limit) {
        if (limit <= 0) {
            limit = DEFAULT_TOP_SIZE;
        }

        String cacheKey = "search:trending:top:" + limit;
        @SuppressWarnings("unchecked")
        List<FeSearchTrendingPO> cached = cacheService.getFromCache(cacheKey, List.class);
        if (cached != null) {
            return cached;
        }

        List<FeSearchTrendingPO> trending = trendingMapper.selectTopKeywords(limit);
        if (trending == null) {
            trending = Collections.emptyList();
        }

        cacheService.putToCache(cacheKey, trending, 5);
        return trending;
    }

    /**
     * 获取默认热门搜索
     */
    public List<FeSearchTrendingPO> getDefaultTop() {
        return getTopKeywords(DEFAULT_TOP_SIZE);
    }
}
