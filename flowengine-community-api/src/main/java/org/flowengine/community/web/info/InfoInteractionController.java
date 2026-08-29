package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.service.InfoInteractionService;
import org.flowengine.community.infrastructure.info.persistence.InfoNoticePO;
import org.springframework.web.bind.annotation.*;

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
        return R.ok(interactionService.publishNotice(notice));
    }
}