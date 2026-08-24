package org.flowengine.search.web.search;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.search.application.search.dto.SearchRequest;
import org.flowengine.search.application.search.dto.SearchResult;
import org.flowengine.search.application.search.service.*;
import org.flowengine.search.infrastructure.search.persistence.FeSearchFavoritePO;
import org.flowengine.search.infrastructure.search.persistence.FeSearchHistoryPO;
import org.flowengine.search.infrastructure.search.persistence.FeSearchSharePO;
import org.flowengine.search.infrastructure.search.persistence.FeSearchTrendingPO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 全局搜索控制器 - 高性能全文搜索API
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/search")
public class SearchController {

    private final FullTextSearchService searchService;
    private final SearchHistoryService historyService;
    private final SearchTrendingService trendingService;
    private final SearchFavoriteService favoriteService;
    private final SearchShareService shareService;

    /**
     * 执行全文搜索
     */
    @SaCheckLogin
    @PostMapping("/query")
    public R<SearchResult> search(@Valid @RequestBody SearchRequest request) {
        String userId = StpUtil.getLoginIdAsString();
        SearchResult result = searchService.search(request, userId);
        return R.ok(result);
    }

    /**
     * 获取搜索建议
     */
    @SaCheckLogin
    @GetMapping("/suggest")
    public R<List<String>> getSuggestions(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "10") int limit) {
        List<String> suggestions = searchService.getSuggestions(keyword, limit);
        return R.ok(suggestions);
    }

    // ==================== 搜索历史接口 ====================

    /**
     * 获取搜索历史
     */
    @SaCheckLogin
    @GetMapping("/history")
    public R<List<FeSearchHistoryPO>> getHistory(
            @RequestParam(defaultValue = "20") int limit) {
        String userId = StpUtil.getLoginIdAsString();
        List<FeSearchHistoryPO> history = historyService.getUserHistory(userId, limit);
        return R.ok(history);
    }

    /**
     * 删除单条历史
     */
    @SaCheckLogin
    @DeleteMapping("/history/{historyId}")
    public R<Boolean> deleteHistory(@PathVariable String historyId) {
        String userId = StpUtil.getLoginIdAsString();
        boolean result = historyService.deleteHistory(userId, historyId);
        return R.ok(result);
    }

    /**
     * 清空搜索历史
     */
    @SaCheckLogin
    @DeleteMapping("/history/clear")
    public R<Void> clearHistory() {
        String userId = StpUtil.getLoginIdAsString();
        historyService.clearUserHistory(userId);
        return R.ok();
    }

    // ==================== 热门搜索接口 ====================

    /**
     * 获取热门搜索
     */
    @SaCheckLogin
    @GetMapping("/trending")
    public R<List<FeSearchTrendingPO>> getTrending(
            @RequestParam(defaultValue = "10") int limit) {
        List<FeSearchTrendingPO> trending = trendingService.getTopKeywords(limit);
        return R.ok(trending);
    }

    // ==================== 收藏接口 ====================

    /**
     * 获取收藏列表
     */
    @SaCheckLogin
    @GetMapping("/favorite")
    public R<List<FeSearchFavoritePO>> getFavorites(
            @RequestParam(defaultValue = "50") int limit) {
        String userId = StpUtil.getLoginIdAsString();
        List<FeSearchFavoritePO> favorites = favoriteService.getUserFavorites(userId, limit);
        return R.ok(favorites);
    }

    /**
     * 添加收藏
     */
    @SaCheckLogin
    @PostMapping("/favorite")
    public R<Void> addFavorite(@RequestBody Map<String, String> params) {
        String userId = StpUtil.getLoginIdAsString();
        favoriteService.addFavorite(
                userId,
                params.get("title"),
                params.get("summary"),
                params.get("sourceModule"),
                params.get("sourceId"),
                params.get("accessUrl"),
                params.get("tags")
        );
        return R.ok();
    }

    /**
     * 取消收藏
     */
    @SaCheckLogin
    @DeleteMapping("/favorite/{favoriteId}")
    public R<Boolean> removeFavorite(@PathVariable String favoriteId) {
        String userId = StpUtil.getLoginIdAsString();
        boolean result = favoriteService.removeFavorite(userId, favoriteId);
        return R.ok(result);
    }

    // ==================== 分享接口 ====================

    /**
     * 分享搜索结果
     */
    @SaCheckLogin
    @PostMapping("/share")
    public R<Void> share(@RequestBody Map<String, Object> params) {
        String userId = StpUtil.getLoginIdAsString();
        @SuppressWarnings("unchecked")
        List<String> userIds = (List<String>) params.get("users");
        shareService.shareToUsers(
                userId,
                params.get("userName") != null ? params.get("userName").toString() : "未知",
                userIds,
                params.get("title") != null ? params.get("title").toString() : "",
                params.get("content") != null ? params.get("content").toString() : "",
                params.get("sourceModule") != null ? params.get("sourceModule").toString() : "",
                params.get("sourceId") != null ? params.get("sourceId").toString() : "",
                params.get("accessUrl") != null ? params.get("accessUrl").toString() : ""
        );
        return R.ok();
    }

    /**
     * 获取分享给我的列表
     */
    @SaCheckLogin
    @GetMapping("/share/toMe")
    public R<Map<String, Object>> getSharedToMe(
            @RequestParam(defaultValue = "50") int limit) {
        String userId = StpUtil.getLoginIdAsString();
        Map<String, Object> result = shareService.getSharedToMe(userId, limit);
        return R.ok(result);
    }

    /**
     * 获取我分享的列表
     */
    @SaCheckLogin
    @GetMapping("/share/mine")
    public R<List<FeSearchSharePO>> getMyShares(
            @RequestParam(defaultValue = "50") int limit) {
        String userId = StpUtil.getLoginIdAsString();
        List<FeSearchSharePO> shares = shareService.getMyShares(userId, limit);
        return R.ok(shares);
    }

    /**
     * 标记分享为已阅读
     */
    @SaCheckLogin
    @PostMapping("/share/{shareId}/read")
    public R<Boolean> markAsRead(@PathVariable String shareId) {
        String userId = StpUtil.getLoginIdAsString();
        boolean result = shareService.markAsRead(userId, shareId);
        return R.ok(result);
    }

    /**
     * 全部标记为已阅读
     */
    @SaCheckLogin
    @PostMapping("/share/readAll")
    public R<Integer> markAllAsRead() {
        String userId = StpUtil.getLoginIdAsString();
        int count = shareService.markAllAsRead(userId);
        return R.ok(count);
    }

    /**
     * 删除分享记录
     */
    @SaCheckLogin
    @DeleteMapping("/share/{shareId}")
    public R<Boolean> deleteShare(@PathVariable String shareId) {
        String userId = StpUtil.getLoginIdAsString();
        boolean result = shareService.deleteShare(userId, shareId);
        return R.ok(result);
    }
}
