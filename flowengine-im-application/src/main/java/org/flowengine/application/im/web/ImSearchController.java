package org.flowengine.application.im.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageSearchRequestDTO;
import org.flowengine.application.im.dto.MessageSearchResponseDTO;
import org.flowengine.application.im.service.ImMessageSearchService;
import org.flowengine.infrastructure.im.po.ImMessageSearchHistoryPO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM消息搜索控制器
 *
 * 20260401-陈伟华-新增：消息搜索功能
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/im/search")
@Tag(name = "IM消息搜索", description = "IM消息搜索相关接口")
public class ImSearchController {

    private final ImMessageSearchService searchService;

    /**
     * 搜索消息
     */
    @PostMapping("/message")
    @Operation(summary = "搜索消息", description = "全文搜索消息内容，支持按时间范围、消息类型过滤")
    public MessageSearchResponseDTO searchMessage(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody MessageSearchRequestDTO request) {
        log.info("[IM-Search] 搜索消息: userId={}, keyword={}", userId, request.keyword());
        return searchService.search(userId, request);
    }

    /**
     * 获取用户搜索历史
     */
    @GetMapping("/history")
    @Operation(summary = "获取搜索历史", description = "获取用户的搜索历史记录")
    public List<ImMessageSearchHistoryPO> getSearchHistory(
            @RequestHeader("X-User-Id") String userId,
            @Parameter(description = "查询条数") @RequestParam(defaultValue = "20") int limit) {
        log.info("[IM-Search] 获取搜索历史: userId={}, limit={}", userId, limit);
        return searchService.getUserSearchHistory(userId, limit);
    }

    /**
     * 获取热门搜索
     */
    @GetMapping("/hot")
    @Operation(summary = "获取热门搜索", description = "获取热门搜索关键词")
    public List<String> getHotSearches(
            @Parameter(description = "查询条数") @RequestParam(defaultValue = "10") int limit) {
        log.info("[IM-Search] 获取热门搜索: limit={}", limit);
        return searchService.getHotSearches(limit);
    }

    /**
     * 清除搜索缓存
     */
    @DeleteMapping("/cache")
    @Operation(summary = "清除搜索缓存", description = "清除指定用户的搜索缓存")
    public void clearSearchCache(@RequestHeader("X-User-Id") String userId) {
        log.info("[IM-Search] 清除搜索缓存: userId={}", userId);
        searchService.clearSearchCache(userId);
    }
}
