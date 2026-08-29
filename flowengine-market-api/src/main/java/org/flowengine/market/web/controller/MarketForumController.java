package org.flowengine.market.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.common.dto.ForumPostCreateDTO;
import org.flowengine.market.application.common.dto.ReplyDTO;
import org.flowengine.common.result.PageResult;
import org.flowengine.market.application.common.vo.ForumPostVO;
import org.flowengine.market.application.forum.service.MarketForumService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

/**
 * 论坛帖子Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/market/forum")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketForumController {

    private final MarketForumService forumService;

    /**
     * 分页查询帖子列表
     *
     * @param category 帖子分类
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    @GetMapping("/post/list")
    @RateLimiter(name = "market:forum:post:list")
    public R<PageResult<ForumPostVO>> postList(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {

        long start = System.currentTimeMillis();
        PageResult<ForumPostVO> result = forumService.getPostPage(category, pageNum, pageSize);
        log.info("[Performance] ForumPostList API, category={}, cost={}ms",
                category, System.currentTimeMillis() - start);
        return R.ok(result);
    }

    /**
     * 获取帖子详情
     *
     * @param id 帖子ID
     * @return 帖子详情
     */
    @GetMapping("/post/{id}")
    @RateLimiter(name = "market:forum:post:detail")
    public R<ForumPostVO> postDetail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        ForumPostVO result = forumService.getPostDetail(id);
        log.info("[Performance] ForumPostDetail API, id={}, cost={}ms", id, System.currentTimeMillis() - start);

        if (result == null) {
            return R.fail("帖子不存在");
        }
        return R.ok(result);
    }

    /**
     * 发布帖子
     *
     * @param dto 创建DTO
     * @return 帖子ID
     */
    @PostMapping("/post/create")
    @RateLimiter(name = "market:forum:post:create")
    public R<String> createPost(@Valid @RequestBody ForumPostCreateDTO dto) {
        long start = System.currentTimeMillis();

        String userId = getCurrentUserId();
        String postId = forumService.createPost(dto, userId);

        log.info("[Performance] CreateForumPost API, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(postId, "发布成功");
    }

    /**
     * 回复帖子
     *
     * @param id  帖子ID
     * @param dto 回复DTO
     * @return 结果
     */
    @PostMapping("/post/{id}/reply")
    @RateLimiter(name = "market:forum:post:reply")
    public R<Void> replyPost(@PathVariable String id, @Valid @RequestBody ReplyDTO dto) {
        long start = System.currentTimeMillis();

        String userId = getCurrentUserId();
        forumService.replyPost(id, dto, userId);

        log.info("[Performance] ReplyForumPost API, postId={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok();
    }

    // ==================== Sa-Token 用户认证 ====================

    /**
     * 获取当前登录用户ID（Sa-Token）
     */
    private String getCurrentUserId() {
        try {
            if (StpUtil.isLogin()) {
                return StpUtil.getLoginIdAsString();
            }
        } catch (Exception e) {
            log.debug("[Market] 获取当前用户ID失败: {}", e.getMessage());
        }
        return "1"; // 未登录默认返回1
    }
}
