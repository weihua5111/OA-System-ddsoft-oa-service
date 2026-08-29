package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.dto.OaTaskShareCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskShareLogVO;
import org.flowengine.oaproject.task.application.dto.OaTaskShareVO;
import org.flowengine.oaproject.task.application.service.OaTaskShareService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 任务分享链接Controller（B-P3-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/share")
@Validated
public class OaTaskShareController extends OaTaskBaseController {

    private final OaTaskShareService shareService;

    public OaTaskShareController(OaTaskShareService shareService) {
        this.shareService = shareService;
    }

    /**
     * 创建分享链接。
     */
    @PostMapping("/create")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SHARE)
    @SaCheckPermission("task:share:add")
    public R<String> create(@RequestBody @Valid OaTaskShareCreateDTO dto) {
        return R.ok(shareService.create(dto, getCurrentUserId()));
    }

    /**
     * 按任务查询分享列表。
     */
    @GetMapping("/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SHARE)
    public R<List<OaTaskShareVO>> list(@RequestParam(required = false) Long taskId) {
        return R.ok(shareService.listByTask(taskId));
    }

    /**
     * 撤销分享。
     */
    @DeleteMapping("/revoke/{shareId}")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SHARE)
    @SaCheckPermission("task:share:remove")
    public R<Void> revoke(@PathVariable Long shareId) {
        shareService.revoke(shareId, getCurrentUserId());
        return R.ok();
    }

    /**
     * 外部访客按令牌访问校验（内部页面校验用）。
     */
    @PostMapping("/verify")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SHARE)
    @SaCheckPermission("task:share:verify")
    public R<OaTaskShareVO> verify(@RequestParam String token,
                                   @RequestParam(required = false) String password) {
        return R.ok(shareService.verify(token, password));
    }

    /**
     * 记录外部访问日志。
     */
    @PostMapping("/log")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SHARE)
    @SaCheckPermission("task:share:log")
    public R<Void> log(@RequestParam Long shareId,
                       @RequestParam(required = false) String visitorName,
                       @RequestParam(required = false) String visitorIp,
                       @RequestParam(required = false) String visitorUa,
                       @RequestParam String action) {
        shareService.logAccess(shareId, visitorName, visitorIp, visitorUa, action);
        return R.ok();
    }

    /**
     * 查询访问日志（审计）。
     */
    @GetMapping("/log/list")
    @RateLimiter(name = OaTaskConstants.RATE_LIMIT_SHARE)
    public R<List<OaTaskShareLogVO>> listLog(@RequestParam Long shareId) {
        return R.ok(shareService.listLog(shareId));
    }

    }