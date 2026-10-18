package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.service.InfoInteractionService;
import org.flowengine.community.infrastructure.info.persistence.InfoNoticePO;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 信息互动接口（点赞/收藏/阅读/公告-消息）
 * <p>
 * 点赞、收藏、阅读均需登录（以当前用户为准）；公告发布/已读为用户个人化操作。
 *
 * @author flowengine
 * @since JDK 25
 */
@RestController
@RequestMapping("/fe/info-c/interact")
public class InfoInteractionController {

    private final InfoInteractionService interactionService;

    public InfoInteractionController(InfoInteractionService interactionService) {
        this.interactionService = interactionService;
    }

    /**
     * ✅ R2-C 审计 C-21：发布公告为管理操作。
     * 模块内无已注册的 info:notice:* 权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 收藏列表（我的收藏，分页）
     */
    @GetMapping("/collections")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> collections(@RequestParam(defaultValue = "1") int pageNo,
                            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(interactionService.myCollections(LoginHelper.getUserIdStr(), pageNo, pageSize));
    }

    /**
     * 点赞/取消点赞（幂等切换，返回 1=已点赞 0=已取消）
     */
    @PostMapping("/like/{articleId}")
    public R<Integer> like(@PathVariable Long articleId) {
        return R.ok(interactionService.toggleLike(articleId, LoginHelper.getUserIdStr(), LoginHelper.getNickName()));
    }

    /**
     * 收藏/取消收藏（幂等切换，返回 1=已收藏 0=已取消）
     */
    @PostMapping("/collect/{articleId}")
    public R<Integer> collect(@PathVariable Long articleId) {
        return R.ok(interactionService.toggleCollect(articleId, LoginHelper.getUserIdStr(), LoginHelper.getNickName()));
    }

    /**
     * 阅读记录（去重，返回是否为新记录）
     */
    @PostMapping("/read/{articleId}")
    public R<Boolean> read(@PathVariable Long articleId) {
        return R.ok(interactionService.recordRead(articleId, LoginHelper.getUserIdStr()));
    }

    /**
     * 公告-消息列表（个人消息 + 全员公告）
     */
    @GetMapping("/notices")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> notices() {
        return R.ok(interactionService.listNotice(LoginHelper.getUserIdStr()));
    }

    /**
     * 标记公告-消息已读
     */
    @PostMapping("/notice/read/{id}")
    public R<Void> noticeRead(@PathVariable Long id) {
        interactionService.markNoticeRead(id, LoginHelper.getUserIdStr());
        return R.ok();
    }

    /**
     * 发布公告（管理端）
     */
    @PostMapping("/notice/publish")
    public R<Long> noticePublish(@RequestBody InfoNoticePO notice) {
        if (!isAdminOperator()) {
            return R.fail("无权限发布公告");
        }
        return R.ok(interactionService.publishNotice(notice));
    }

    /**
     * 栏目角标数（各栏目文章总数 + 当前用户未读数）
     * <p>
     * 对齐旧系统 getInfoColumnNum 接口，返回 [{columnId, counts, unRead}]
     *
     * @param columnIds 栏目ID列表（逗号分隔）
     * @param videoFlag 视频标志（1仅视频 0仅图文，不传则不限）
     */
    @GetMapping("/column-counts")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> columnCounts(@RequestParam String columnIds,
                             @RequestParam(required = false) String videoFlag) {
        List<String> ids = Arrays.asList(columnIds.split(","));
        return R.ok(interactionService.getColumnCounts(ids, LoginHelper.getUserIdStr(), videoFlag));
    }

    /**
     * 分类角标数（各分类文章总数 + 当前用户未读数）
     * <p>
     * 对齐旧系统 getInfoClassNum 接口，返回 [{classId, counts, unRead}]
     *
     * @param classIds  分类ID列表（逗号分隔）
     * @param videoFlag 视频标志（1仅视频 0仅图文，不传则不限）
     */
    @GetMapping("/class-counts")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> classCounts(@RequestParam String classIds,
                            @RequestParam(required = false) String videoFlag) {
        List<String> ids = Arrays.asList(classIds.split(","));
        return R.ok(interactionService.getClassCounts(ids, LoginHelper.getUserIdStr(), videoFlag));
    }
}