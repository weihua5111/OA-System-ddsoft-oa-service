package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.*;
import org.flowengine.oaproject.task.application.service.OaTaskCommentService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * OA任务评论Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/comment")
@Validated
public class OaTaskCommentController extends OaTaskBaseController {

    private static final Logger log = LoggerFactory.getLogger(OaTaskCommentController.class);

    private final OaTaskCommentService commentService;

    public OaTaskCommentController(OaTaskCommentService commentService) {
        this.commentService = commentService;
    }

    /**
     * 获取评论列表(树形)
     */
    @GetMapping("/list/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getCommentList(@PathVariable Long taskId) {
        List<OaTaskCommentVO> tree = commentService.getCommentTree(taskId);
        return R.ok(tree);
    }

    /**
     * 分页查询评论
     */
    @GetMapping("/page/{taskId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    public R<?> getCommentPage(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        List<OaTaskCommentVO> comments = commentService.getCommentPage(taskId, pageNo, pageSize);
        return R.ok(comments);
    }

    /**
     * 创建评论
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:comment:add")
    public R<?> createComment(@RequestBody @Valid OaTaskCommentCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();
        String userPhoto = getCurrentUserPhoto();

        Long id = commentService.createComment(dto, userId, userName, userPhoto);
        log.info("[Performance] Comment created, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 回复评论
     */
    @PostMapping("/reply/{parentId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:comment:add")
    public R<?> replyComment(@PathVariable Long parentId, @RequestBody @Valid OaTaskCommentCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        String userName = getCurrentUserUserName();
        String userPhoto = getCurrentUserPhoto();

        Long id = commentService.replyComment(parentId, dto, userId, userName, userPhoto);
        log.info("[Performance] Comment replied, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新评论
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:comment:edit")
    public R<?> updateComment(@PathVariable Long id, @Validated @RequestBody OaTaskCommentCreateDTO dto) {
        commentService.updateComment(id, dto.comment(), getCurrentUserId());
        return R.ok();
    }

    /**
     * 删除评论
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:comment:remove")
    public R<?> deleteComment(@PathVariable Long id) {
        commentService.deleteComment(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 点赞评论
     */
    @PostMapping("/like/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:comment:like")
    public R<?> likeComment(@PathVariable Long id) {
        commentService.likeComment(id);
        return R.ok();
    }

    /**
     * 取消点赞
     */
    @DeleteMapping("/unlike/{id}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:comment:like")
    public R<?> unlikeComment(@PathVariable Long id) {
        commentService.unlikeComment(id);
        return R.ok();
    }

    /**
     * 批量删除评论
     */
    @DeleteMapping("/delete/batch")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_TASK)
    @SaCheckPermission("task:comment:remove")
    public R<?> batchDeleteComments(@RequestBody List<Long> ids) {
        commentService.batchDeleteComments(ids, getCurrentUserId());
        return R.ok();
    }

    private String getCurrentUserPhoto() {
        return null;
    }
}
