package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.dto.InfoAuditDTO;
import org.flowengine.community.application.info.dto.InfoReplySaveDTO;
import org.flowengine.community.application.info.service.InfoReplyService;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 信息回复接口（两级回复浏览与发布）
 * <p>
 * 回复浏览匿名可读；发布/删除需要登录态。
 *
 */
@RestController
@RequestMapping("/fe/info-c/reply")
@SaCheckLogin
public class InfoReplyController {

    private final InfoReplyService replyService;

    public InfoReplyController(InfoReplyService replyService) {
        this.replyService = replyService;
    }

    /**
     * R2-C 审计 C-22：回复审核/置顶/加精为管理操作。
     * 模块内无已注册的 info:reply:* 权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 文章回复分页（一级回复 + 二级子回复）
     */
    @GetMapping("/page/{articleId}")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> page(@PathVariable Long articleId,
                     @RequestParam(defaultValue = "1") int pageNo,
                     @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(replyService.page(articleId, pageNo, pageSize, LoginHelper.getUserIdStr()));
    }

    /**
     * 发布回复（一级回复 replyId 为空；回复某条一级回复时带 replyId 即为二级回复）
     */
    @PostMapping("/add")
    @RateLimiter(name = "communityCommentLimiter")
    public R<Long> add(@Valid @RequestBody InfoReplySaveDTO dto) {
        return R.ok(replyService.add(dto, LoginHelper.getUserIdStr(),
            LoginHelper.getNickName(), null));
    }

    /**
     * 删除回复（本人或文章作者）
     */
    @PostMapping("/delete/{id}")
    public R<Void> delete(@PathVariable Long id) {
        replyService.delete(id, LoginHelper.getUserIdStr());
        return R.ok();
    }

    /**
     * 回复详情（编辑回显）
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> detail(@PathVariable Long id) {
        return R.ok(replyService.detail(id, LoginHelper.getUserIdStr()));
    }

    /**
     * 回复点赞/取消点赞（幂等切换，返回 1=已点赞 0=已取消）
     */
    @PostMapping("/like/{replyId}")
    public R<Integer> like(@PathVariable Long replyId) {
        return R.ok(replyService.toggleReplyLike(replyId,
            LoginHelper.getUserIdStr(), LoginHelper.getNickName()));
    }

    /**
     * 审核回复（管理端）
     */
    @PostMapping("/audit")
    public R<Void> audit(@Valid @RequestBody InfoAuditDTO dto) {
        if (!isAdminOperator()) {
            return R.fail("无权限审核回复");
        }
        replyService.audit(dto, LoginHelper.getUserIdStr());
        return R.ok();
    }

    /**
     * 置顶回复（管理端，flag: 1置顶 0取消）
     */
    @PostMapping("/top/{id}")
    public R<Void> top(@PathVariable Long id, @RequestParam String flag) {
        if (!isAdminOperator()) {
            return R.fail("无权限置顶回复");
        }
        replyService.setTop(id, flag);
        return R.ok();
    }

    /**
     * 加精回复（管理端，flag: 1加精 0取消）
     */
    @PostMapping("/elite/{id}")
    public R<Void> elite(@PathVariable Long id, @RequestParam String flag) {
        if (!isAdminOperator()) {
            return R.fail("无权限加精回复");
        }
        replyService.setElite(id, flag);
        return R.ok();
    }

    /**
     * 采纳/取消采纳最佳回复（flag: 1采纳 0取消）
     * <p>
     * 权限判定留在 Service：只有文章作者本人或内容管理员可采纳。
     * 这里不加 isAdminOperator 前置拦截，否则会误伤「文章作者采纳自己文章下的回复」。
     */
    @PostMapping("/accept/{id}")
    public R<Void> accept(@PathVariable Long id, @RequestParam String flag) {
        replyService.setAccept(id, flag, LoginHelper.getUserIdStr());
        return R.ok();
    }
}