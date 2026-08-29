package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.dto.InfoReplySaveDTO;
import org.flowengine.community.application.info.service.InfoReplyService;
import org.springframework.web.bind.annotation.*;

/**
 * 信息回复接口（两级回复浏览与发布）
 * <p>
 * 回复浏览匿名可读；发布/删除需要登录态。
 *
 * @author flowengine
 * @since JDK 25
 */
@RestController
@RequestMapping("/fe/info-c/reply")
public class InfoReplyController {

    private final InfoReplyService replyService;

    public InfoReplyController(InfoReplyService replyService) {
        this.replyService = replyService;
    }

    /**
     * 文章回复分页（一级回复 + 二级子回复）
     */
    @GetMapping("/page/{articleId}")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> page(@PathVariable Long articleId,
                     @RequestParam(defaultValue = "1") int pageNo,
                     @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(replyService.page(articleId, pageNo, pageSize));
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
        return R.ok(replyService.detail(id));
    }
}