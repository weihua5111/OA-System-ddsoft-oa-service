package org.flowengine.wiki.web.wiki;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.wiki.application.wiki.dto.WikiArticleCreateDTO;
import org.flowengine.wiki.application.wiki.dto.WikiArticleQueryDTO;
import org.flowengine.wiki.application.wiki.dto.WikiArticleUpdateDTO;
import org.flowengine.wiki.application.wiki.service.WikiArticleService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 词条管理接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/wiki/article")
@Tag(name = "词条管理", description = "词条CRUD操作接口")
public class WikiArticleController {

    private final WikiArticleService articleService;

    @GetMapping("/list")
    @Operation(summary = "分页查询词条列表", description = "根据条件分页查询词条")
    public R<Map<String, Object>> list(@Valid WikiArticleQueryDTO query) {
        return R.ok(articleService.findArticlePage(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取词条详情", description = "根据ID获取词条详情，包含用户点赞/收藏状态")
    public R<Map<String, Object>> detail(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        articleService.increaseViewCountAsync(id);
        return R.ok(articleService.getArticleDetail(id, userId));
    }

    @SaCheckPermission("wiki:article:edit")
    @PostMapping
    @Operation(summary = "创建词条", description = "创建新词条")
    public R<Long> create(@Valid @RequestBody WikiArticleCreateDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        Long articleId = articleService.createArticle(dto, userId);
        return R.ok(articleId);
    }

    @SaCheckPermission("wiki:article:edit")
    @PutMapping
    @Operation(summary = "更新词条", description = "更新词条内容，同时生成版本历史")
    public R<Void> update(@Valid @RequestBody WikiArticleUpdateDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        boolean success = articleService.updateArticle(dto, userId);
        return success ? R.ok() : R.fail("更新失败");
    }

    @SaCheckPermission("wiki:article:edit")
    @DeleteMapping("/{id}")
    @Operation(summary = "删除词条", description = "软删除词条")
    public R<Void> delete(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        boolean success = articleService.deleteArticle(id, userId);
        return success ? R.ok() : R.fail("删除失败");
    }

    @GetMapping("/search")
    @Operation(summary = "搜索词条", description = "根据关键词搜索词条")
    public R<List<Map<String, Object>>> search(
            @Parameter(description = "搜索关键词") @RequestParam String keyword,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "12") int pageSize) {
        return R.ok(articleService.searchArticles(keyword, pageNo, pageSize));
    }

    @GetMapping("/hot")
    @Operation(summary = "获取热门词条", description = "获取阅读量最高的词条")
    public R<List<Map<String, Object>>> hot(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "10") int limit) {
        return R.ok(articleService.getHotArticles(limit));
    }

    @GetMapping("/latest")
    @Operation(summary = "获取最新词条", description = "获取最新发布的词条")
    public R<List<Map<String, Object>>> latest(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "10") int limit) {
        return R.ok(articleService.getLatestArticles(limit));
    }

    @GetMapping("/top")
    @Operation(summary = "获取置顶词条", description = "获取所有置顶词条")
    public R<List<Map<String, Object>>> top() {
        return R.ok(articleService.getTopArticles());
    }

    @GetMapping("/essence")
    @Operation(summary = "获取精华词条", description = "获取精华推荐词条")
    public R<List<Map<String, Object>>> essence(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "10") int limit) {
        return R.ok(articleService.getEssenceArticles(limit));
    }

    @PostMapping("/{id}/like")
    @Operation(summary = "词条点赞", description = "对词条进行点赞")
    public R<Void> like(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return R.fail(401, "请先登录");
        }
        boolean success = articleService.likeArticle(id, userId);
        return success ? R.ok() : R.fail("点赞失败或已点赞");
    }

    @DeleteMapping("/{id}/like")
    @Operation(summary = "取消点赞", description = "取消对词条的点赞")
    public R<Void> unlike(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return R.fail(401, "请先登录");
        }
        boolean success = articleService.unlikeArticle(id, userId);
        return success ? R.ok() : R.fail("取消点赞失败");
    }

    @PostMapping("/{id}/favorite")
    @Operation(summary = "收藏词条", description = "收藏词条")
    public R<Void> favorite(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return R.fail(401, "请先登录");
        }
        boolean success = articleService.favoriteArticle(id, userId);
        return success ? R.ok() : R.fail("收藏失败或已收藏");
    }

    @DeleteMapping("/{id}/favorite")
    @Operation(summary = "取消收藏", description = "取消收藏词条")
    public R<Void> unfavorite(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return R.fail(401, "请先登录");
        }
        boolean success = articleService.unfavoriteArticle(id, userId);
        return success ? R.ok() : R.fail("取消收藏失败");
    }

    @GetMapping("/{id}/version")
    @Operation(summary = "获取版本历史", description = "获取词条的版本修改历史")
    public R<List<Map<String, Object>>> versionHistory(@PathVariable Long id) {
        return R.ok(articleService.getVersionHistory(id));
    }

    @GetMapping("/{id}/version/{version}")
    @Operation(summary = "获取指定版本详情", description = "获取词条指定版本的内容")
    public R<Map<String, Object>> versionDetail(@PathVariable Long id, @PathVariable Integer version) {
        return R.ok(articleService.getVersionDetail(id, version));
    }

    @GetMapping("/user/favorites")
    @Operation(summary = "获取用户收藏列表", description = "获取当前用户的收藏词条列表")
    public R<Map<String, Object>> userFavorites(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "12") int pageSize) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return R.fail(401, "请先登录");
        }
        return R.ok(articleService.getUserFavorites(userId, pageNo, pageSize));
    }

    @GetMapping("/user/articles")
    @Operation(summary = "获取用户词条列表", description = "获取当前用户创建的词条列表")
    public R<Map<String, Object>> userArticles(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "12") int pageSize) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return R.fail(401, "请先登录");
        }
        return R.ok(articleService.getUserArticles(userId, pageNo, pageSize));
    }

    private Long getCurrentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
