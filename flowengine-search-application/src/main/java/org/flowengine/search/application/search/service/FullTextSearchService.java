package org.flowengine.search.application.search.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.search.application.search.dto.SearchRequest;
import org.flowengine.search.application.search.dto.SearchResult;
import org.flowengine.search.application.search.vo.SearchResultVO;
import org.flowengine.search.infrastructure.search.mapper.FeSearchIndexConfigMapper;
import org.flowengine.search.infrastructure.search.persistence.FeSearchIndexConfigPO;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * 全文检索核心服务 - 支持PostgreSQL/ES双模式
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FullTextSearchService {

    private final SearchCacheService cacheService;
    private final SearchHistoryService historyService;
    private final FeSearchIndexConfigMapper indexConfigMapper;
    private final ObjectMapper objectMapper;

    /**
     * 执行全文搜索
     */
    public SearchResult search(SearchRequest request, String userId) {
        long startTime = System.currentTimeMillis();

        // 构建缓存key
        String cacheKey = buildCacheKey(request);
        SearchResult cached = cacheService.getFromCache(cacheKey, SearchResult.class);
        if (cached != null) {
            return cached;
        }

        // 获取启用的索引配置
        List<FeSearchIndexConfigPO> configs = getEnabledIndices(request.getSearchType());

        // 并行查询各模块
        List<SearchResultVO> allResults = new ArrayList<>();
        Map<String, Integer> moduleCountMap = new HashMap<>();

        for (FeSearchIndexConfigPO config : configs) {
            try {
                List<SearchResultVO> results = searchModule(config, request);
                if (results != null && !results.isEmpty()) {
                    allResults.addAll(results);
                    moduleCountMap.put(config.getIndexName(), results.size());
                }
            } catch (Exception e) {
                log.error("搜索模块失败: index={}, error={}", config.getIndexName(), e.getMessage());
            }
        }

        // 按权重和相关性排序
        allResults.sort((a, b) -> {
            int weightCompare = Integer.compare(
                b.getWeight() != null ? b.getWeight() : 0,
                a.getWeight() != null ? a.getWeight() : 0
            );
            if (weightCompare != 0) return weightCompare;
            return Integer.compare(
                b.getRelevanceScore() != null ? b.getRelevanceScore() : 0,
                a.getRelevanceScore() != null ? a.getRelevanceScore() : 0
            );
        });

        // 分页
        int total = allResults.size();
        int fromIndex = (request.getPage() - 1) * request.getPageSize();
        int toIndex = Math.min(fromIndex + request.getPageSize(), total);

        List<SearchResultVO> pageResults = fromIndex < total
                ? allResults.subList(fromIndex, toIndex)
                : Collections.emptyList();

        SearchResult result = SearchResult.builder()
                .results(new ArrayList<>(pageResults))
                .total((long) total)
                .page(request.getPage())
                .pageSize(request.getPageSize())
                .moduleCountMap(moduleCountMap)
                .build();

        // 缓存结果
        cacheService.putToCache(cacheKey, result, 1);

        // 异步保存搜索历史
        long duration = System.currentTimeMillis() - startTime;
        historyService.saveHistoryAsync(userId, request.getKeyword(),
                request.getSourceModule(), request.getSearchType(),
                total, duration);

        return result;
    }

    /**
     * 获取启用的索引列表
     */
    private List<FeSearchIndexConfigPO> getEnabledIndices(String searchType) {
        if (searchType != null && !"ALL".equalsIgnoreCase(searchType)) {
            FeSearchIndexConfigPO config = indexConfigMapper.selectByIndexName(searchType);
            return config != null ? List.of(config) : Collections.emptyList();
        }
        return indexConfigMapper.selectEnabled();
    }

    /**
     * 搜索单个模块
     */
    private List<SearchResultVO> searchModule(FeSearchIndexConfigPO config, SearchRequest request) {
        // 根据配置动态构建SQL
        String tableName = config.getTableName();
        String searchFields = config.getSearchFields();
        String titleField = config.getTitleField();
        String pkField = config.getPkField();
        Integer weight = config.getSearchWeight();

        log.debug("搜索模块: table={}, fields={}, keyword={}", tableName, searchFields, request.getKeyword());
        return Collections.emptyList();
    }

    /**
     * 构建缓存key
     */
    private String buildCacheKey(SearchRequest request) {
        return String.format("search:result:%s:%s:%d:%d",
                request.getKeyword(),
                request.getSearchType(),
                request.getPage(),
                request.getPageSize());
    }

    /**
     * 获取搜索建议
     */
    public List<String> getSuggestions(String keyword, int limit) {
        if (keyword == null || keyword.trim().length() < 1) {
            return Collections.emptyList();
        }
        return historyService.getKeywordSuggestions(keyword.trim(), limit);
    }
}
