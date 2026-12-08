package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * IM 旧版搜索控制器（已废弃）
 *
 * <p>原实现依赖可伪造的 {@code X-User-Id}，且搜索服务为 stub。
 * 正式能力请使用 {@code GET /fe/im/message/search}（Sa-Token 鉴权）。</p>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/im/search")
@Tag(name = "IM消息搜索(废弃)", description = "已废弃，请改用 GET /fe/im/message/search")
@SaCheckLogin
public class ImSearchController {

    private static final String DEPRECATED_MSG = "已废弃，请使用 GET /fe/im/message/search";

    @PostMapping("/message")
    @Operation(summary = "搜索消息(废弃)")
    public R<Map<String, Object>> searchMessage(@RequestBody(required = false) Map<String, Object> body) {
        log.warn("[IM-Search] deprecated POST /fe/im/search/message called");
        return R.fail(DEPRECATED_MSG);
    }

    @GetMapping("/history")
    @Operation(summary = "获取搜索历史(废弃)")
    public R<List<Object>> getSearchHistory(
            @Parameter(description = "查询条数") @RequestParam(defaultValue = "20") int limit) {
        log.warn("[IM-Search] deprecated GET /fe/im/search/history called, limit={}", limit);
        return R.ok(Collections.emptyList());
    }

    @GetMapping("/hot")
    @Operation(summary = "获取热门搜索(废弃)")
    public R<List<String>> getHotSearches(
            @Parameter(description = "查询条数") @RequestParam(defaultValue = "10") int limit) {
        log.warn("[IM-Search] deprecated GET /fe/im/search/hot called, limit={}", limit);
        return R.ok(Collections.emptyList());
    }

    @DeleteMapping("/cache")
    @Operation(summary = "清除搜索缓存(废弃)")
    public R<Void> clearSearchCache() {
        log.warn("[IM-Search] deprecated DELETE /fe/im/search/cache called");
        return R.fail(DEPRECATED_MSG);
    }
}
