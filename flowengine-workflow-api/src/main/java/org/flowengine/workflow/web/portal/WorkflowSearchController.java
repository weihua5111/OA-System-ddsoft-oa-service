package org.flowengine.workflow.web.portal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.portal.dto.SearchHistoryDTO;
import org.flowengine.workflow.application.portal.dto.SearchFavoriteDTO;
import org.flowengine.workflow.application.portal.dto.SearchResultDTO;
import org.flowengine.workflow.application.portal.service.GlobalSearchApplicationService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 工作流全局搜索控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/search")
@Tag(name = "全局搜索管理", description = "全局搜索、历史记录和收藏管理")
@SaCheckLogin
public class WorkflowSearchController {

    private final GlobalSearchApplicationService searchService;

    /**
     * 全局搜索接口
     */
    @GetMapping
    @Operation(summary = "全局搜索", description = "在所有模块中搜索关键词，支持分页")
    public R<SearchResultDTO> globalSearch(
            @Parameter(description = "搜索关键词") @RequestParam String keyword,
            @Parameter(description = "搜索类型：all=全部, workflow=流程, document=文档, task=任务, meeting=会议, project=项目, objective=目标, schedule=日程, file=文件, user=用户, form=表单, note=笔记, contract=合同, notice=公告, community=社区") @RequestParam(required = false, defaultValue = "all") String searchType,
            @Parameter(description = "当前用户ID（忽略，取登录态）") @RequestParam(required = false) String userId,
            @Parameter(description = "页码，从 1 开始") @RequestParam(required = false, defaultValue = "1") int pageNum,
            @Parameter(description = "每页条数，上限 100") @RequestParam(required = false, defaultValue = "20") int pageSize) {
        // 忽略客户端 userId，统一取登录态，防读取/写入他人搜索历史
        String currentUserId = LoginHelper.getUserIdStr();
        SearchResultDTO result = searchService.globalSearch(keyword, searchType, currentUserId, pageNum, pageSize);
        return R.ok(result);
    }

    /**
     * 获取搜索历史
     */
    @GetMapping("/history")
    @Operation(summary = "获取搜索历史", description = "获取当前用户的搜索历史记录（去重）")
    public R<List<SearchHistoryDTO>> getSearchHistory(
            @Parameter(description = "当前用户ID（忽略，取登录态）") @RequestParam(required = false) String userId,
            @Parameter(description = "返回数量限制") @RequestParam(required = false, defaultValue = "20") int limit) {
        String currentUserId = LoginHelper.getUserIdStr();
        List<SearchHistoryDTO> history = searchService.getSearchHistory(currentUserId, limit);
        return R.ok(history);
    }

    /**
     * 获取搜索收藏
     */
    @GetMapping("/favorite")
    @Operation(summary = "获取搜索收藏", description = "获取当前用户的搜索收藏列表")
    public R<List<SearchFavoriteDTO>> getSearchFavorites(
            @Parameter(description = "当前用户ID（忽略，取登录态）") @RequestParam(required = false) String userId) {
        String currentUserId = LoginHelper.getUserIdStr();
        List<SearchFavoriteDTO> favorites = searchService.getSearchFavorites(currentUserId);
        return R.ok(favorites);
    }

    /**
     * 收藏搜索关键词
     */
    @PostMapping("/favorite")
    @Operation(summary = "收藏关键词", description = "将搜索关键词添加到收藏列表")
    public R<Long> favoriteKeyword(
            @Parameter(description = "当前用户ID（忽略，取登录态）") @RequestParam(required = false) String userId,
            @Parameter(description = "关键词") @RequestParam String keyword,
            @Parameter(description = "收藏名称") @RequestParam(required = false) String name,
            @Parameter(description = "搜索类型") @RequestParam(required = false, defaultValue = "all") String searchType,
            @Parameter(description = "备注") @RequestParam(required = false) String remark) {
        String currentUserId = LoginHelper.getUserIdStr();
        Long id = searchService.favoriteKeyword(currentUserId, keyword, name, searchType, remark);
        return R.ok(id);
    }

    /**
     * 取消收藏
     */
    @DeleteMapping("/favorite/{id}")
    @Operation(summary = "取消收藏", description = "从收藏列表中移除指定记录")
    public R<Void> unfavoriteKeyword(
            @Parameter(description = "收藏记录ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID（忽略，取登录态）") @RequestParam(required = false) String userId) {
        String currentUserId = LoginHelper.getUserIdStr();
        searchService.unfavoriteKeyword(id, currentUserId);
        return R.ok("success");
    }

    /**
     * 删除单条搜索历史
     */
    @DeleteMapping("/history")
    @Operation(summary = "删除搜索历史", description = "删除指定的搜索历史记录")
    public R<Void> deleteSearchHistory(
            @Parameter(description = "当前用户ID（忽略，取登录态）") @RequestParam(required = false) String userId,
            @Parameter(description = "关键词") @RequestParam String keyword) {
        String currentUserId = LoginHelper.getUserIdStr();
        searchService.deleteSearchHistory(currentUserId, keyword);
        return R.ok("success");
    }

    /**
     * 清空搜索历史
     */
    @DeleteMapping("/history/all")
    @Operation(summary = "清空搜索历史", description = "清空当前用户的所有搜索历史")
    public R<Void> clearSearchHistory(
            @Parameter(description = "当前用户ID（忽略，取登录态）") @RequestParam(required = false) String userId) {
        String currentUserId = LoginHelper.getUserIdStr();
        searchService.clearSearchHistory(currentUserId);
        return R.ok("success");
    }

    /**
     * 清空搜索收藏
     */
    @DeleteMapping("/favorite/all")
    @Operation(summary = "清空搜索收藏", description = "清空当前用户的所有搜索收藏")
    public R<Void> clearSearchFavorites(
            @Parameter(description = "当前用户ID（忽略，取登录态）") @RequestParam(required = false) String userId) {
        String currentUserId = LoginHelper.getUserIdStr();
        searchService.clearSearchFavorites(currentUserId);
        return R.ok("success");
    }
}
