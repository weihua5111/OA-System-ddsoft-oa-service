package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.dto.InfoArticleQueryDTO;
import org.flowengine.community.application.info.dto.InfoAuditDTO;
import org.flowengine.community.application.info.dto.InfoBatchAuditDTO;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.flowengine.community.application.info.service.InfoColumnService;
import org.flowengine.community.application.info.service.InfoInteractionService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 信息平台管理接口（待审/全部/置顶加精/轮播/审核）
 * <p>
 * 管理端能力：文章管理列表、审核流、置顶/加精/轮播/热门开关。
 * 权限边界：简单审核模式，鉴权由上游 Sa-Token 拦截控制，本层只做业务处理。
 *
 */
@RestController
@RequestMapping("/fe/info-c/manage")
@SaCheckLogin
public class InfoManageController {

    private final InfoArticleService articleService;
    private final InfoColumnService columnService;
    private final InfoInteractionService interactionService;

    public InfoManageController(InfoArticleService articleService, InfoColumnService columnService,
                               InfoInteractionService interactionService) {
        this.articleService = articleService;
        this.columnService = columnService;
        this.interactionService = interactionService;
    }

    /**
     * R2-C 审计 C-18：审核/置顶/加精/轮播为内容管理操作。
     * 模块内无已注册的 info:article:* 权限点，沿用 LoginHelper 管理员判定口径，
     * 避免新增未注册权限点导致全员 403（细粒度权限点待菜单注册后再切 @SaCheckPermission）。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 管理端文章分页（默认全部状态，可按审核状态筛选）
     * <p>本接口返回的是全站文章（含待审/被拒、不受发布可见范围限制），
     * 与本类其余管理接口同一口径：只有内容管理员可查。</p>
     */
    @GetMapping("/page")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> page(InfoArticleQueryDTO query) {
        if (!isAdminOperator()) {
            return R.fail("无权限查看信息管理列表");
        }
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
        if (!isAdminOperator()) {
            return R.fail("无权限查看待审核数量");
        }
        return R.ok(columnService.badgeCounts(LoginHelper.getUserIdStr()));
    }

    /**
     * 文章审核（通过/拒绝，需附审核意见）
     */
    @PostMapping("/audit")
    public R<Void> audit(@RequestBody InfoAuditDTO dto) {
        if (!isAdminOperator()) {
            return R.fail("无权限审核文章");
        }
        articleService.audit(dto, LoginHelper.getUserIdStr(), LoginHelper.getNickName());
        return R.ok();
    }

    /**
     * 批量审核（整批同结论，逐条留档审核日志）
     * <p>
     * 返回 success/failed：失败的是「文章已被删除」这类单条业务冲突，其余异常整批回滚，
     * 不做「部分成功也算成功」的静默吞掉。
     */
    @PostMapping("/batch/audit")
    public R<Map<String, Object>> batchAudit(@RequestBody InfoBatchAuditDTO dto) {
        if (!isAdminOperator()) {
            return R.fail("无权限审核文章");
        }
        return R.ok(articleService.batchAudit(dto, LoginHelper.getUserIdStr(), LoginHelper.getNickName()));
    }

    /**
     * 批量删除（管理端运营删除，跳过「仅作者本人」校验）
     */
    @PostMapping("/batch/delete")
    public R<Map<String, Object>> batchDelete(@RequestBody List<Long> ids) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除文章");
        }
        return R.ok(articleService.batchDelete(ids, LoginHelper.getUserIdStr(), LoginHelper.getNickName(), true));
    }

    /**
     * 置顶/取消置顶
     */
    @PostMapping("/top/{id}")
    public R<Void> top(@PathVariable Long id, @RequestParam(defaultValue = "0") String flag) {
        if (!isAdminOperator()) {
            return R.fail("无权限置顶文章");
        }
        articleService.setTop(id, flag);
        return R.ok();
    }

    /**
     * 加精/取消加精
     */
    @PostMapping("/elite/{id}")
    public R<Void> elite(@PathVariable Long id, @RequestParam(defaultValue = "0") String flag) {
        if (!isAdminOperator()) {
            return R.fail("无权限加精文章");
        }
        articleService.setElite(id, flag);
        return R.ok();
    }

    /**
     * 轮播开关
     */
    @PostMapping("/banner/{id}")
    public R<Void> banner(@PathVariable Long id, @RequestParam(defaultValue = "0") String flag) {
        if (!isAdminOperator()) {
            return R.fail("无权限设置轮播");
        }
        articleService.setBanner(id, flag);
        return R.ok();
    }

    /**
     * 统计数据（部门分布、近7天趋势、热门排行）
     * <p>
     * 统计是全组织口径的聚合（含发布人分布），原先无判定会让普通员工看到
     * 他人发文量与阅读排行，与本类其余管理接口的权限口径补齐。
     */
    @GetMapping("/stat")
    public R<Map<String, Object>> stat() {
        if (!isAdminOperator()) {
            return R.fail("无权限查看信息统计");
        }
        return R.ok(articleService.stat());
    }

    /**
     * 公告管理分页（全员公告带已读人数，个人消息带接收人姓名）
     * <p>
     * scope：broadcast=仅全员公告，personal=仅个人消息，不传则不限。
     */
    @GetMapping("/notice/page")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> noticePage(@RequestParam(required = false) String keyword,
                           @RequestParam(required = false) String type,
                           @RequestParam(required = false) String scope,
                           @RequestParam(defaultValue = "1") int pageNo,
                           @RequestParam(defaultValue = "20") int pageSize) {
        if (!isAdminOperator()) {
            return R.fail("无权限查看公告列表");
        }
        return R.ok(interactionService.noticePage(keyword, type, scope, pageNo, pageSize));
    }

    /**
     * 撤回公告（逻辑删除，接收人的铃铛与未读数同批消失）
     */
    @PostMapping("/notice/delete/{id}")
    public R<Void> noticeDelete(@PathVariable Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限撤回公告");
        }
        interactionService.removeNotice(id);
        return R.ok();
    }
}