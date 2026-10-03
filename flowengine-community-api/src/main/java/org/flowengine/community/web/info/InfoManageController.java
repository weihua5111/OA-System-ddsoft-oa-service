package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.dto.InfoArticleQueryDTO;
import org.flowengine.community.application.info.dto.InfoAuditDTO;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.flowengine.community.application.info.service.InfoColumnService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import org.springframework.validation.annotation.Validated;

/**
 * 信息平台管理接口（待审/全部/置顶加精/轮播/审核）
 * <p>
 * 管理端能力：文章管理列表、审核流、置顶/加精/轮播/热门开关。
 * 权限边界：简单审核模式，鉴权由上游 Sa-Token 拦截控制，本层只做业务处理。
 *
 * @author flowengine
 * @since JDK 25
 */
@RestController
@RequestMapping("/fe/info-c/manage")
public class InfoManageController {

    private final InfoArticleService articleService;
    private final InfoColumnService columnService;

    public InfoManageController(InfoArticleService articleService, InfoColumnService columnService) {
        this.articleService = articleService;
        this.columnService = columnService;
    }

    /**
     * 管理端文章分页（默认全部状态，可按审核状态筛选）
     */
    @GetMapping("/page")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> page(InfoArticleQueryDTO query) {
        // 管理端固定 queryType=manage
        if (query.getQueryType() == null) {
            query.setQueryType("manage");
        }
        return R.ok(articleService.page(query, LoginHelper.getUserIdStr()));
    }

    /**
     * 待审核文章数量（管理端角标，按栏目聚合）
     */
    @GetMapping("/pending-count")
    @RateLimiter(name = "communityCommonLimiter")
    public R<Map<String, Object>> pendingCount() {
        return R.ok(columnService.badgeCounts(LoginHelper.getUserIdStr()));
    }

    /**
     * 文章审核（通过/拒绝，需附审核意见）
     */
    @PostMapping("/audit")
    public R<Void> audit(@Validated @RequestBody InfoAuditDTO dto) {
        articleService.audit(dto, LoginHelper.getUserIdStr());
        return R.ok();
    }

    /**
     * 置顶/取消置顶
     */
    @PostMapping("/top/{id}")
    public R<Void> top(@PathVariable Long id, @RequestParam(defaultValue = "0") String flag) {
        articleService.setTop(id, flag);
        return R.ok();
    }

    /**
     * 加精/取消加精
     */
    @PostMapping("/elite/{id}")
    public R<Void> elite(@PathVariable Long id, @RequestParam(defaultValue = "0") String flag) {
        articleService.setElite(id, flag);
        return R.ok();
    }

    /**
     * 轮播开关
     */
    @PostMapping("/banner/{id}")
    public R<Void> banner(@PathVariable Long id, @RequestParam(defaultValue = "0") String flag) {
        articleService.setBanner(id, flag);
        return R.ok();
    }
}